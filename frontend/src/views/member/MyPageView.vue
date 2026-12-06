<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { getMember, updateMe, withdraw } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'
import {
  SCHOOL_LEVELS,
  GRADES_BY_SCHOOL,
  isReservedNickname,
  validateNewPassword,
} from '@/constants/member'

const auth = useAuthStore()
const router = useRouter()

/* ───── 프로필 불러오기 ───── */
const loading = ref(true)
const loadError = ref('')
const member = computed(() => auth.member)
const followCounts = ref(null)

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  try {
    const me = await auth.fetchMe()
    resetProfileForm()
    loadFollowCounts(me.memberId)
  } catch (error) {
    loadError.value = getErrorMessage(error, '회원 정보를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

/** 팔로잉 · 팔로워 수 (실패해도 마이페이지는 그대로 보여준다) */
async function loadFollowCounts(memberId) {
  try {
    const { data } = await getMember(memberId)
    followCounts.value = { following: data.followingCount, follower: data.followerCount }
  } catch {
    followCounts.value = null
  }
}

onMounted(loadProfile)

/* ───── 프로필 · 학습 목표 수정 ───── */
const profile = reactive({
  nickname: '',
  schoolLevel: '고등학교',
  grade: '',
  targetLevel: '',
  dailyGoalCount: 5,
})
const profileSaving = ref(false)
const profileMessage = ref({ type: '', text: '' })

const gradeOptions = computed(() => GRADES_BY_SCHOOL[profile.schoolLevel] ?? [])

watch(
  () => profile.schoolLevel,
  () => {
    if (profile.grade && !gradeOptions.value.includes(profile.grade)) {
      profile.grade = gradeOptions.value[0]
    }
  },
)

function resetProfileForm() {
  const m = auth.member
  if (!m) return
  profile.nickname = m.nickname
  profile.schoolLevel = m.schoolLevel
  profile.grade = m.grade ?? ''
  profile.targetLevel = m.targetLevel ?? ''
  profile.dailyGoalCount = m.dailyGoalCount
}

async function saveProfile() {
  profileMessage.value = { type: '', text: '' }
  const nickname = profile.nickname.trim()
  const goal = Number(profile.dailyGoalCount)
  if (nickname.length < 2 || nickname.length > 20) {
    profileMessage.value = { type: 'error', text: '닉네임은 2~20자로 입력해 주세요.' }
    return
  }
  if (isReservedNickname(nickname)) {
    profileMessage.value = { type: 'error', text: '사용할 수 없는 닉네임입니다.' }
    return
  }
  if (!Number.isInteger(goal) || goal < 1 || goal > 100) {
    profileMessage.value = {
      type: 'error',
      text: '하루 목표 문항 수는 1~100 사이로 입력해 주세요.',
    }
    return
  }

  profileSaving.value = true
  try {
    const { data } = await updateMe({
      nickname,
      schoolLevel: profile.schoolLevel,
      grade: profile.grade || null,
      targetLevel: profile.targetLevel.trim(),
      dailyGoalCount: goal,
    })
    auth.member = data
    resetProfileForm()
    profileMessage.value = { type: 'success', text: '회원 정보가 수정되었어요.' }
  } catch (error) {
    profileMessage.value = { type: 'error', text: getErrorMessage(error, '수정하지 못했어요.') }
  } finally {
    profileSaving.value = false
  }
}

/* ───── 비밀번호 변경 ───── */
const passwordForm = reactive({ currentPassword: '', newPassword: '', newPasswordConfirm: '' })
const passwordSaving = ref(false)
const passwordMessage = ref({ type: '', text: '' })

async function changePassword() {
  passwordMessage.value = { type: '', text: '' }
  const { currentPassword, newPassword, newPasswordConfirm } = passwordForm
  if (!currentPassword) {
    passwordMessage.value = { type: 'error', text: '현재 비밀번호를 입력해 주세요.' }
    return
  }
  const newPasswordError = validateNewPassword(newPassword)
  if (newPasswordError) {
    passwordMessage.value = { type: 'error', text: newPasswordError }
    return
  }
  if (newPassword !== newPasswordConfirm) {
    passwordMessage.value = { type: 'error', text: '새 비밀번호가 일치하지 않습니다.' }
    return
  }

  passwordSaving.value = true
  try {
    await updateMe({ currentPassword, newPassword })
    Object.assign(passwordForm, { currentPassword: '', newPassword: '', newPasswordConfirm: '' })
    passwordMessage.value = { type: 'success', text: '비밀번호가 변경되었어요.' }
  } catch (error) {
    passwordMessage.value = { type: 'error', text: getErrorMessage(error, '변경하지 못했어요.') }
  } finally {
    passwordSaving.value = false
  }
}

/* ───── 회원 탈퇴 ───── */
const withdrawing = ref(false)
const withdrawError = ref('')

async function onWithdraw() {
  withdrawError.value = ''
  const ok = window.confirm(
    '정말 탈퇴하시겠어요?\n탈퇴하면 같은 계정으로 다시 로그인할 수 없어요. 작성한 글과 댓글은 "탈퇴한 회원"으로 남아요.',
  )
  if (!ok) return

  withdrawing.value = true
  try {
    await withdraw()
    auth.clearAuth()
    router.replace({ name: 'home' })
  } catch (error) {
    withdrawError.value = getErrorMessage(error, '탈퇴하지 못했어요.')
    withdrawing.value = false
  }
}
</script>

<template>
  <section class="mypage">
    <h1 class="page-title">마이페이지</h1>
    <p class="page-desc">프로필과 학습 목표를 관리해요.</p>

    <div v-if="loading && !member" class="card state-box">회원 정보를 불러오는 중…</div>

    <div v-else-if="loadError && !member" class="card state-box">
      <p>{{ loadError }}</p>
      <button class="btn btn-secondary" type="button" @click="loadProfile">다시 시도</button>
    </div>

    <template v-else-if="member">
      <!-- 프로필 요약 -->
      <div class="card summary">
        <div class="avatar" aria-hidden="true">{{ member.nickname.charAt(0) }}</div>
        <div class="summary-body">
          <p class="nickname">{{ member.nickname }}</p>
          <p class="meta">{{ member.name }} · {{ member.email }}</p>
          <p class="meta">
            {{ member.schoolLevel }} {{ member.grade ?? '' }}
            <span v-if="member.targetLevel"> · 목표: {{ member.targetLevel }}</span>
            · 하루 {{ member.dailyGoalCount }}문항
          </p>
          <p v-if="followCounts" class="follow-counts">
            <RouterLink :to="{ name: 'my-follows', query: { type: 'follower' } }">
              <strong>{{ followCounts.follower }}</strong> 팔로워
            </RouterLink>
            <RouterLink :to="{ name: 'my-follows', query: { type: 'following' } }">
              <strong>{{ followCounts.following }}</strong> 팔로잉
            </RouterLink>
          </p>
        </div>
      </div>

      <!-- 프로필 · 학습 목표 수정 -->
      <div class="card">
        <h2 class="section-title">프로필 · 학습 목표</h2>
        <form class="form" novalidate @submit.prevent="saveProfile">
          <div class="form-row">
            <div class="field">
              <label for="email">이메일</label>
              <input id="email" class="input" :value="member.email" disabled />
            </div>
            <div class="field">
              <label for="nickname">닉네임</label>
              <input id="nickname" v-model="profile.nickname" class="input" maxlength="20" />
            </div>
          </div>

          <div class="form-row">
            <div class="field">
              <label for="schoolLevel">학교급</label>
              <select id="schoolLevel" v-model="profile.schoolLevel" class="input">
                <option v-for="level in SCHOOL_LEVELS" :key="level" :value="level">
                  {{ level }}
                </option>
              </select>
            </div>
            <div class="field">
              <label for="grade">학년</label>
              <select id="grade" v-model="profile.grade" class="input">
                <option v-if="!profile.grade" value="" disabled>선택해 주세요</option>
                <option v-for="grade in gradeOptions" :key="grade" :value="grade">
                  {{ grade }}
                </option>
              </select>
            </div>
          </div>

          <div class="form-row">
            <div class="field">
              <label for="targetLevel">학습 목표</label>
              <input
                id="targetLevel"
                v-model="profile.targetLevel"
                class="input"
                maxlength="100"
                placeholder="예: 내신 1등급"
              />
            </div>
            <div class="field">
              <label for="dailyGoalCount">하루 목표 문항 수</label>
              <input
                id="dailyGoalCount"
                v-model.number="profile.dailyGoalCount"
                class="input"
                type="number"
                min="1"
                max="100"
              />
            </div>
          </div>

          <p
            v-if="profileMessage.text"
            class="alert"
            :class="profileMessage.type === 'success' ? 'alert-success' : 'alert-error'"
            role="status"
          >
            {{ profileMessage.text }}
          </p>

          <div class="actions">
            <button class="btn btn-secondary" type="button" @click="resetProfileForm">
              되돌리기
            </button>
            <button class="btn btn-primary" type="submit" :disabled="profileSaving">
              {{ profileSaving ? '저장 중…' : '저장' }}
            </button>
          </div>
        </form>
      </div>

      <!-- 비밀번호 변경 -->
      <div class="card">
        <h2 class="section-title">비밀번호 변경</h2>
        <form class="form" novalidate @submit.prevent="changePassword">
          <div class="field">
            <label for="currentPassword">현재 비밀번호</label>
            <input
              id="currentPassword"
              v-model="passwordForm.currentPassword"
              class="input"
              type="password"
              autocomplete="current-password"
            />
          </div>
          <div class="form-row">
            <div class="field">
              <label for="newPassword">새 비밀번호</label>
              <input
                id="newPassword"
                v-model="passwordForm.newPassword"
                class="input"
                type="password"
                autocomplete="new-password"
                placeholder="8자 이상"
              />
            </div>
            <div class="field">
              <label for="newPasswordConfirm">새 비밀번호 확인</label>
              <input
                id="newPasswordConfirm"
                v-model="passwordForm.newPasswordConfirm"
                class="input"
                type="password"
                autocomplete="new-password"
              />
            </div>
          </div>

          <p
            v-if="passwordMessage.text"
            class="alert"
            :class="passwordMessage.type === 'success' ? 'alert-success' : 'alert-error'"
            role="status"
          >
            {{ passwordMessage.text }}
          </p>

          <div class="actions">
            <button class="btn btn-primary" type="submit" :disabled="passwordSaving">
              {{ passwordSaving ? '변경 중…' : '비밀번호 변경' }}
            </button>
          </div>
        </form>
      </div>

      <!-- 회원 탈퇴 -->
      <div class="card danger-zone">
        <div>
          <h2 class="section-title">회원 탈퇴</h2>
          <p class="meta">탈퇴하면 같은 계정으로 다시 로그인할 수 없어요.</p>
          <p v-if="withdrawError" class="alert alert-error" role="alert">{{ withdrawError }}</p>
        </div>
        <button class="btn btn-danger" type="button" :disabled="withdrawing" @click="onWithdraw">
          {{ withdrawing ? '처리 중…' : '탈퇴하기' }}
        </button>
      </div>
    </template>
  </section>
</template>

<style scoped>
.mypage {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 720px;
  margin: 0 auto;
}

.mypage .page-desc {
  margin-bottom: 8px;
}

.summary {
  display: flex;
  align-items: center;
  gap: 20px;
}

.avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  font-size: 26px;
  font-weight: 700;
}

.nickname {
  margin: 0 0 4px;
  font-size: 20px;
  font-weight: 700;
}

.meta {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.follow-counts {
  display: flex;
  gap: 16px;
  margin: 8px 0 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.follow-counts a:hover {
  color: var(--color-primary);
}

.follow-counts strong {
  color: var(--color-text);
}

.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.danger-zone {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.danger-zone .section-title {
  margin-bottom: 4px;
}

.danger-zone .alert {
  margin-top: 8px;
}

@media (max-width: 600px) {
  .form-row {
    grid-template-columns: 1fr;
  }

  .danger-zone {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
