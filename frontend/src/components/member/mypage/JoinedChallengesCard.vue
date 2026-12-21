<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { getChallenges } from '@/api/challenge'
import { getErrorMessage } from '@/utils/error'

/**
 * 참여 중인 챌린지 (GET /api/challenges?joined=true&status=ongoing) 최대 3개.
 * 항목: ChallengeSummary { challengeId, title, daysLeft, targetCount,
 *   myParticipation: { status, displayStatus, currentCount, progressRate } }
 * "전체 보기" 는 챌린지 목록의 내 챌린지 탭(?tab=mine → joined=true)으로 보낸다.
 */
const MAX_ITEMS = 3
// 첫 불러오기가 끝나면(성공 · 실패) 알린다. 내 활동 탭이 목록 위치로 스크롤을 다시 맞출 때 쓴다.
const emit = defineEmits(['settled'])

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getChallenges({
      joined: true,
      status: 'ongoing',
      page: 0,
      size: MAX_ITEMS,
    })
    result.value = data
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '참여 중인 챌린지를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await load()
  emit('settled')
})

const progress = (challenge) => Math.round(Number(challenge.myParticipation?.progressRate ?? 0))
</script>

<template>
  <div class="card">
    <div class="card-head">
      <h2 class="section-title">
        참여 중인 챌린지
        <span v-if="result?.totalElements" class="count">{{ result.totalElements }}</span>
      </h2>
      <RouterLink :to="{ name: 'challenges', query: { tab: 'mine' } }" class="text-link more">
        전체 보기 →
      </RouterLink>
    </div>

    <p v-if="loading && !result" class="state-text" role="status">챌린지를 불러오는 중…</p>

    <div v-else-if="errorMessage && !result" class="state-row" role="alert">
      <p>{{ errorMessage }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <p v-else-if="result && result.content.length === 0" class="state-text">
      진행 중인 챌린지에 참여하고 있지 않아요.
      <RouterLink :to="{ name: 'challenges' }" class="text-link">챌린지 둘러보기</RouterLink>
    </p>

    <ul v-else-if="result" class="challenge-list">
      <li v-for="challenge in result.content" :key="challenge.challengeId">
        <RouterLink
          :to="{ name: 'challenge-detail', params: { challengeId: challenge.challengeId } }"
          class="challenge"
        >
          <span class="title-row">
            <span class="title">{{ challenge.title }}</span>
            <span class="days">D-{{ challenge.daysLeft }}</span>
          </span>
          <span
            class="bar"
            role="progressbar"
            :aria-valuenow="progress(challenge)"
            aria-valuemin="0"
            aria-valuemax="100"
            :aria-label="`${challenge.title} 진행률 ${progress(challenge)}%`"
          >
            <span
              class="bar-fill"
              :style="{ width: `${Math.min(100, progress(challenge))}%` }"
            ></span>
          </span>
          <span class="meta">
            {{ challenge.myParticipation?.currentCount ?? 0 }} / {{ challenge.targetCount }} ·
            {{ progress(challenge) }}%
          </span>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.section-title {
  margin: 0;
  font-size: 17px;
}

.count {
  margin-left: 4px;
  color: var(--color-primary);
}

.more {
  flex-shrink: 0;
  font-size: 13px;
}

.state-text {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row p {
  margin: 0;
}

.challenge-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.challenge {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.challenge:hover {
  border-color: var(--color-primary-border);
  background: var(--color-bg);
}

.title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 0;
}

.title {
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.days {
  flex-shrink: 0;
  color: var(--color-text-sub);
  font-size: 13px;
}

.bar {
  display: block;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--color-surface-subtle);
}

.bar-fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--color-success);
}

.meta {
  font-size: 13px;
  color: var(--color-text-sub);
}
</style>
