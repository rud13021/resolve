<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  deleteChallenge,
  getChallenge,
  joinChallenge,
  leaveChallenge,
  syncChallengeProgress,
} from '@/api/challenge'
import WriterLink from '@/components/board/WriterLink.vue'
import ChallengeBanner from '@/components/challenge/ChallengeBanner.vue'
import ChallengeAttendanceCalendar from '@/components/challenge/ChallengeAttendanceCalendar.vue'
import ChallengeProgressBar from '@/components/challenge/ChallengeProgressBar.vue'
import ChallengeRanking from '@/components/challenge/ChallengeRanking.vue'
import ChallengeTierBadge from '@/components/challenge/ChallengeTierBadge.vue'
import ChallengeTierLadder from '@/components/challenge/ChallengeTierLadder.vue'
import GoalTypeBadge from '@/components/challenge/GoalTypeBadge.vue'
import AppModal from '@/components/common/AppModal.vue'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'
import { useToastStore } from '@/stores/toast'
import {
  DISPLAY_STATUS,
  PHASE_LABEL,
  categoryLabel,
  dDayText,
  displayStatusMessage,
  formatPeriod,
  goalSentence,
  goalTypeOf,
  isStreakType,
  shortDate,
  studyLinkOf,
  tierOf,
} from '@/utils/challenge'
import { formatDate } from '@/utils/date'
import { getErrorCode, getErrorMessage } from '@/utils/error'

const auth = useAuthStore()
const membership = useMembershipStore()
const toast = useToastStore()
const route = useRoute()
const router = useRouter()

const challenge = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const notFound = ref(false)
const busy = ref('') // 진행 중인 동작: join · sync · leave · delete
const actionError = ref('')
const confirmOpen = ref(false)
const pending = ref(null)

const challengeId = computed(() => route.params.challengeId)

async function load({ quiet = false } = {}) {
  if (!quiet) loading.value = true
  errorMessage.value = ''
  notFound.value = false
  try {
    const { data } = await getChallenge(challengeId.value)
    challenge.value = data
  } catch (error) {
    challenge.value = null
    notFound.value = error.response?.status === 404
    errorMessage.value = getErrorMessage(error, '챌린지를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(challengeId, () => load(), { immediate: true })

const mine = computed(() => challenge.value?.myParticipation ?? null)
const phase = computed(() => challenge.value?.status)
const ended = computed(() => phase.value === 'ended')
const seated = computed(() => ['IN_PROGRESS', 'COMPLETED'].includes(mine.value?.status))
const full = computed(() => {
  const c = challenge.value
  return !!c?.maxParticipants && !seated.value && c.participantCount >= c.maxParticipants
})
const streak = computed(() => (isStreakType(challenge.value?.goalType) ? mine.value : null))
const unitWord = computed(() => (goalTypeOf(challenge.value?.goalType).unit === '일' ? '일' : '개'))

/** 연속형: 오늘 이미 인정됐는지에 따라 안내 문구 */
const countedTodayText = computed(() =>
  (mine.value?.countedToday ?? 0) > 0 ? '오늘도 이어갔어요' : '오늘 풀면 이어져요',
)

/** 바로 학습하러 가기 (§15-2). 노출: 진행 중 IN_PROGRESS = 주 버튼, 시작 전 IN_PROGRESS · 진행 중 COMPLETED = 보조 버튼 (Q28) */
const studyLink = computed(() => (challenge.value ? studyLinkOf(challenge.value) : null))
const studyMode = computed(() => {
  if (!auth.isLoggedIn || !mine.value || ended.value) return null
  if (mine.value.status === 'IN_PROGRESS') return phase.value === 'ongoing' ? 'primary' : 'upcoming'
  if (mine.value.status === 'COMPLETED' && phase.value === 'ongoing') return 'completed'
  return null
})
const studyHint = computed(() => {
  if (studyMode.value === 'upcoming')
    return `시작일(${shortDate(challenge.value.startDate)})부터 반영돼요.`
  if (studyMode.value === 'completed') return '완주했어요. 더 풀어도 진행도는 그대로예요.'
  return studyLink.value?.hint ?? ''
})

const statusInfo = computed(() => (mine.value ? DISPLAY_STATUS[mine.value.displayStatus] : null))

/** 다른 참여자의 기록이 보이면 삭제를 미리 막는다 (취소한 참여자의 기록은 서버 409 로 안내) */
const othersContributed = computed(
  () =>
    challenge.value?.ranking?.some(
      (row) => row.member.memberId !== auth.memberId && row.currentCount > 0,
    ) ?? false,
)

const participantText = computed(() => {
  const c = challenge.value
  return c.maxParticipants
    ? `${c.participantCount} / ${c.maxParticipants}명`
    : `${c.participantCount}명`
})

const HAS_CONTRIBUTIONS_MESSAGE =
  '다른 참여자의 기록이 있어 삭제할 수 없어요. 꼭 지워야 한다면 관리자에게 문의해 주세요.'

async function run(kind, action) {
  busy.value = kind
  actionError.value = ''
  try {
    await action()
  } catch (error) {
    actionError.value =
      getErrorCode(error) === 'CHALLENGE_HAS_CONTRIBUTIONS'
        ? HAS_CONTRIBUTIONS_MESSAGE
        : getErrorMessage(error)
    // 상태가 바뀌었을 수 있으니 (정원 · 종료 · 취소 등) 최신 정보로 다시 그린다.
    if (error.response?.status === 409) load({ quiet: true })
  } finally {
    busy.value = ''
  }
}

function goLogin() {
  router.push({ name: 'login', query: { redirect: route.fullPath } })
}

function join() {
  if (!auth.isLoggedIn) {
    goLogin()
    return
  }
  run('join', async () => {
    const { data } = await joinChallenge(challengeId.value)
    toast.success(
      data.rejoined
        ? '다시 참여했어요. 지금부터 푼 문제가 다시 반영돼요.'
        : '참여했어요! 지금부터 푼 문제가 반영돼요.',
    )
    await load({ quiet: true })
  })
}

function sync() {
  run('sync', async () => {
    const { data } = await syncChallengeProgress(challengeId.value)
    const newTier = tierOf(data.newTier)
    if (data.newlyCompleted) {
      toast.show(`‘${challenge.value.title}’ 챌린지를 완주했어요! 👑`, { type: 'celebrate' })
    } else if (newTier) {
      toast.show(`‘${challenge.value.title}’ ${newTier.label} 달성! ${newTier.icon}`, {
        type: 'celebrate',
      })
    } else if (data.addedCount > 0) {
      toast.success(`빠진 기록 ${data.addedCount}개를 반영했어요.`)
    } else {
      toast.show('이미 최신 진행도예요.')
    }
    if (challenge.value?.official && (data.newlyCompleted || data.newTier === 'GOLD')) {
      await membership.fetchStatus()
    }
    await load({ quiet: true })
  })
}

function askLeave() {
  pending.value = {
    kind: 'leave',
    title: '참여 취소',
    message: '참여를 취소해도 지금까지 기록은 남아요. 끝나기 전이라면 다시 참여할 수 있어요.',
    confirmLabel: '참여 취소',
  }
  confirmOpen.value = true
}

function askDelete() {
  pending.value = {
    kind: 'delete',
    title: '챌린지 삭제',
    message: '삭제하면 되돌릴 수 없어요. 참여 기록도 함께 사라져요.',
    confirmLabel: '삭제',
  }
  confirmOpen.value = true
}

async function runPending() {
  const kind = pending.value?.kind
  if (kind === 'leave') {
    await run('leave', async () => {
      await leaveChallenge(challengeId.value)
      toast.show('참여를 취소했어요. 기록은 남아 있어요.')
      await load({ quiet: true })
    })
  } else if (kind === 'delete') {
    await run('delete', async () => {
      await deleteChallenge(challengeId.value)
      toast.success('챌린지를 삭제했어요.')
      router.replace({ name: 'challenges' })
    })
  }
  confirmOpen.value = false
}
</script>

<template>
  <section class="detail-page">
    <RouterLink :to="{ name: 'challenges' }" class="back-link">← 챌린지 목록</RouterLink>

    <div v-if="loading" class="card state-box">챌린지를 불러오는 중…</div>

    <div v-else-if="errorMessage" class="card state-box">
      <p>{{ notFound ? '삭제되었거나 존재하지 않는 챌린지예요.' : errorMessage }}</p>
      <button v-if="!notFound" type="button" class="btn btn-secondary" @click="load()">
        다시 시도
      </button>
      <RouterLink v-else :to="{ name: 'challenges' }" class="text-link">목록으로</RouterLink>
    </div>

    <template v-else-if="challenge">
      <header class="hero card" :class="`hero-${challenge.goalType.toLowerCase()}`">
        <!-- 이미지가 없거나 불러오지 못하면 유형별 기본 배너 (§15-3, T-FB2-1) -->
        <ChallengeBanner :image-url="challenge.imageUrl ?? ''" :goal-type="challenge.goalType" />
        <div class="hero-body">
          <div class="badges">
            <span v-if="challenge.official" class="official-badge">★ 공식</span>
            <GoalTypeBadge :goal-type="challenge.goalType" />
            <span class="phase" :class="`phase-${phase}`">
              {{ PHASE_LABEL[phase] }} · {{ dDayText(challenge) }}
            </span>
          </div>
          <h1 class="title">{{ challenge.title }}</h1>
          <p class="meta">
            <span>{{ categoryLabel(challenge.category) }}</span>
            <span>{{ formatPeriod(challenge.startDate, challenge.endDate) }}</span>
            <span>참여 {{ participantText }}</span>
            <span>개설 <WriterLink :writer="challenge.creator" /></span>
          </p>
        </div>
      </header>
      <div class="layout">
        <div class="main-col">
          <section class="card block">
            <h2 class="block-title">목표</h2>
            <p class="goal-sentence">{{ goalSentence(challenge) }}</p>
            <p class="goal-note">참여한 뒤의 기록만 세요. 참여를 취소한 동안의 풀이는 세지 않아요.</p>
            <p v-if="challenge.description" class="description">{{ challenge.description }}</p>

            <div v-if="challenge.official" class="official-reward-box">
              <div class="official-reward-head">
                <span class="reward-tag">⚡ 공식 챌린지 보상</span>
                <strong>최대 AI 크레딧 +3회 지급</strong>
              </div>
              <ul class="official-reward-list">
                <li><strong>골드(75%) 달성:</strong> AI 크레딧 <strong>+1회</strong> 즉시 지급</li>
                <li><strong>챌린지 완주(100%):</strong> AI 크레딧 <strong>+2회</strong> 즉시 지급</li>
              </ul>
              <p class="official-reward-note">
                지급된 크레딧은 유효기간이 없는 영구 크레딧이며, 일일 무료 5회를 모두 사용한 뒤 자동으로 차감됩니다.
              </p>
            </div>
          </section>

          <section v-if="mine" class="card block">
            <h2 class="block-title">
              {{ challenge.goalType === 'STUDY_DAYS' ? '출석 달력' : streak ? '연속 달력' : '활동 달력' }}
            </h2>
            <ChallengeAttendanceCalendar
              :start-date="challenge.startDate"
              :end-date="challenge.endDate"
              :activity-dates="mine.activityDates ?? []"
              :counting-since="mine.countingSince"
              :goal-type="challenge.goalType"
              :legacy-count="mine.legacyCount ?? 0"
            />
          </section>

          <section class="card block">
            <h2 class="block-title">
              참여자 랭킹 <small>(상위 50명)</small>
            </h2>
            <ChallengeRanking
              :ranking="challenge.ranking ?? []"
              :target-count="challenge.targetCount"
              :my-member-id="auth.memberId"
            />
          </section>
        </div>

        <aside class="side-col">
          <section class="card block my-block">
            <h2 class="block-title">내 진행</h2>

            <template v-if="mine">
              <p class="status-line">
                <span v-if="statusInfo" class="status-badge" :class="`tone-${statusInfo.tone}`">
                  {{ statusInfo.label }}
                </span>
                {{ displayStatusMessage(mine.displayStatus, phase) }}
                <ChallengeTierBadge :tier="mine.tier" />
              </p>
              <div v-if="streak" class="streak-box" :class="{ alive: streak.streakAlive }">
                <p class="streak-now">
                  <span aria-hidden="true">🔥</span>
                  지금 <strong>{{ streak.currentStreak ?? 0 }}일</strong> 연속
                </p>
                <p class="streak-sub">
                  최고 기록 {{ streak.bestStreak ?? mine.currentCount }}일 ·
                  {{
                    streak.streakAlive
                      ? countedTodayText
                      : phase === 'ongoing' && mine.status === 'IN_PROGRESS'
                        ? '오늘 풀면 1일부터 다시 시작해요'
                        : '연속 기록이 멈췄어요'
                  }}
                </p>
              </div>
              <ChallengeProgressBar
                :current="mine.currentCount"
                :target="challenge.targetCount"
                :rate="Number(mine.progressRate)"
                :completed="mine.displayStatus === 'COMPLETED'"
              />
              <ul class="my-facts">
                <li v-if="mine.rank && mine.status !== 'DROPPED'">
                  순위 <strong>{{ mine.rank }}위</strong>
                </li>
                <li v-if="phase === 'ongoing' && mine.status === 'IN_PROGRESS'">
                  오늘 <strong>{{ mine.countedToday ?? 0 }}개</strong> 반영됐어요
                </li>
                <li v-if="mine.completedAt">완주 {{ formatDate(mine.completedAt) }}</li>
              </ul>
              <ChallengeTierLadder
                class="tier-block"
                :thresholds="challenge.tierThresholds ?? []"
                :current="mine.currentCount"
                :history="mine.tierHistory ?? []"
                :unit="unitWord"
              />
            </template>
            <p v-else class="not-joined">
              {{ ended ? '끝난 챌린지예요.' : '아직 참여하지 않았어요.' }}
            </p>

            <div class="actions">
              <!-- 완주 인증하기 (§15-6, T-FB5-0 · 1): 내 참여가 완주일 때만, 끝난 뒤에도 보인다. 중복 공유는 막지 않는다 -->
              <RouterLink
                v-if="auth.isLoggedIn && mine?.status === 'COMPLETED'"
                :to="{ name: 'board-new', query: { fromChallenge: challenge.challengeId } }"
                class="btn btn-secondary btn-block"
              >
                <span aria-hidden="true">🎉</span> 완주 인증하기
              </RouterLink>
              <!-- 바로 학습하러 가기 (§15-2, T-FB1-2 ~ 7). 링크라 busy 와 상관없이 누를 수 있다 -->
              <template v-if="studyMode">
                <RouterLink
                  :to="studyLink.to"
                  class="btn btn-block study-btn"
                  :class="studyMode === 'primary' ? 'btn-primary' : 'btn-secondary'"
                >
                  <span aria-hidden="true">{{ studyLink.icon }}</span>
                  {{ studyMode === 'completed' ? '계속 학습하기' : studyLink.label }}
                </RouterLink>
                <p class="hint study-hint">{{ studyHint }}</p>
              </template>
              <template v-if="!ended">
                <button
                  v-if="!auth.isLoggedIn"
                  type="button"
                  class="btn btn-primary btn-block"
                  @click="goLogin"
                >
                  로그인하고 참여하기
                </button>
                <template v-else-if="!mine || mine.status === 'DROPPED'">
                  <button
                    type="button"
                    class="btn btn-primary btn-block"
                    :disabled="full || !!busy"
                    @click="join"
                  >
                    <template v-if="full">정원이 다 찼어요</template>
                    <template v-else-if="busy === 'join'">참여하는 중…</template>
                    <template v-else>{{ mine ? '다시 참여하기' : '참여하기' }}</template>
                  </button>
                </template>
                <template v-else-if="mine.status === 'IN_PROGRESS'">
                  <button
                    v-if="phase === 'ongoing'"
                    type="button"
                    class="btn btn-secondary btn-block"
                    :disabled="!!busy"
                    @click="sync"
                  >
                    {{ busy === 'sync' ? '확인하는 중…' : '진행도 새로고침' }}
                  </button>
                  <button
                    type="button"
                    class="btn btn-link leave-btn"
                    :disabled="!!busy"
                    @click="askLeave"
                  >
                    참여 취소
                  </button>
                </template>
              </template>

              <template v-if="challenge.createdByMe">
                <button
                  type="button"
                  class="btn btn-danger btn-block"
                  :disabled="othersContributed || !!busy"
                  :aria-describedby="othersContributed ? 'delete-reason' : undefined"
                  @click="askDelete"
                >
                  챌린지 삭제
                </button>
                <p v-if="othersContributed" id="delete-reason" class="hint">
                  {{ HAS_CONTRIBUTIONS_MESSAGE }}
                </p>
              </template>
            </div>

            <p v-if="actionError" class="alert alert-error action-error" role="alert">
              {{ actionError }}
            </p>
          </section>
        </aside>
      </div>
    </template>

    <AppModal v-model:open="confirmOpen" :title="pending?.title ?? ''">
      <p class="confirm-message">{{ pending?.message }}</p>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="!!busy"
          @click="confirmOpen = false"
        >
          닫기
        </button>
        <button type="button" class="btn btn-danger" :disabled="!!busy" @click="runPending">
          {{ busy ? '처리 중…' : pending?.confirmLabel }}
        </button>
      </template>
    </AppModal>
  </section>
</template>

<style scoped>
.detail-page {
  max-width: 1040px;
  margin: 0 auto;
}

.back-link {
  display: inline-block;
  margin-bottom: 14px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.back-link:hover {
  color: var(--color-primary);
}

.hero {
  overflow: hidden;
  padding: 0;
  margin-bottom: 16px;
  background: linear-gradient(120deg, var(--color-primary-soft), var(--color-surface));
}

.hero-correct_count {
  background: linear-gradient(120deg, var(--color-success-bg), var(--color-surface));
}

.hero-study_days {
  background: linear-gradient(120deg, var(--color-warn-bg), var(--color-surface));
}

.hero-streak_solve {
  background: linear-gradient(120deg, #fff1e6, var(--color-surface));
}

.hero-wrong_resolve {
  background: linear-gradient(120deg, var(--color-ai-soft), var(--color-surface));
}

.hero-body {
  padding: 22px 24px;
}

.badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.official-badge,
.status-badge {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  font-size: 12px;
  font-weight: 700;
  border-radius: 999px;
}

.official-badge {
  color: #fff;
  background: var(--color-primary);
}

.phase {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

.phase-upcoming {
  color: var(--color-warn);
}

.phase-ended {
  color: var(--color-text-muted);
}

.title {
  margin: 10px 0 8px;
  font-size: 24px;
  line-height: 1.35;
  word-break: keep-all;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 16px;
  align-items: start;
}

.main-col,
.side-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.side-col {
  position: sticky;
  top: 88px;
}

.block {
  margin: 0;
}

.block-title {
  margin: 0 0 12px;
  font-size: 17px;
}

.block-title small {
  font-size: 13px;
  font-weight: 500;
  color: var(--color-text-muted);
}

.goal-sentence {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.6;
  word-break: keep-all;
}

.goal-note {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.description {
  margin: 14px 0 0;
  padding-top: 14px;
  white-space: pre-wrap;
  line-height: 1.7;
  border-top: 1px solid var(--color-border);
}

.status-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: 0 0 12px;
  font-size: 14px;
  font-weight: 600;
}

.tone-primary {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.tone-success {
  color: var(--color-success);
  background: var(--color-success-bg);
}

.tone-muted {
  color: var(--color-text-sub);
  background: var(--color-surface-subtle);
}

.my-facts {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 12px 0 0;
  padding: 0;
  font-size: 14px;
  color: var(--color-text-sub);
  list-style: none;
}

.my-facts strong {
  color: var(--color-text);
}

.not-joined {
  margin: 0;
  color: var(--color-text-sub);
}

.actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 16px;
}

.actions:empty {
  display: none;
}

.study-btn {
  gap: 6px;
  min-height: 48px;
  font-size: 15.5px;
}

.hint.study-hint {
  margin: -2px 0 4px;
}

/* 참여 취소는 위험 동작이 아닌 보조 행동이라 글자 링크 모양으로 낮춘다 (Q29, 동작 · 확인 모달은 그대로) */
.leave-btn {
  align-self: center;
  min-height: 36px;
  color: var(--color-text-sub);
  font-weight: 500;
}

.leave-btn:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.hint {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--color-text-sub);
}

.action-error {
  margin: 12px 0 0;
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
}

@media (max-width: 900px) {
  .layout {
    grid-template-columns: minmax(0, 1fr);
  }

  .side-col {
    position: static;
    order: -1;
  }

  .hero-body {
    padding: 18px;
  }

  .title {
    font-size: 20px;
  }
}
.streak-box {
  margin: 12px 0 4px;
  padding: 10px 12px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.streak-box.alive {
  background: #fff1e6;
  border-color: #fdba74;
}

.streak-now {
  margin: 0;
  font-size: 15px;
}

.streak-now strong {
  font-size: 20px;
  color: #c2410c;
}

.streak-sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--color-text-sub);
}

.tier-block {
  margin-top: 14px;
}

.official-reward-box {
  margin-top: 14px;
  padding: 14px 16px;
  border: 1px solid #ddd6fe;
  border-radius: var(--radius-sm, 10px);
  background: linear-gradient(135deg, #f5f3ff 0%, #eff6ff 100%);
}

.official-reward-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  font-size: 14px;
  color: var(--color-text);
}

.reward-tag {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--color-ai, #6d28d9);
  color: #ffffff;
  font-size: 11.5px;
  font-weight: 700;
}

.official-reward-list {
  margin: 0;
  padding-left: 18px;
  font-size: 13.5px;
  line-height: 1.65;
  color: var(--color-text);
}

.official-reward-note {
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--color-text-sub);
}
</style>
