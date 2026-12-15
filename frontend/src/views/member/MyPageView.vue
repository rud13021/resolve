<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { checkLoginId, checkNickname } from '@/api/auth'
import { getMember, setLoginId, updateMe, withdraw } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { getErrorField, getErrorMessage } from '@/utils/error'
import { useAvailabilityCheck } from '@/composables/useAvailabilityCheck'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'
import PasswordRules from '@/components/member/PasswordRules.vue'
import {
  SCHOOL_LEVELS,
  GRADES_BY_SCHOOL,
  LOGIN_ID_MAX_LENGTH,
  NICKNAME_MAX_LENGTH,
  validateDailyGoalCount,
  validateLoginId,
  validateNewPassword,
  validateNickname,
} from '@/constants/member'

const auth = useAuthStore()
const router = useRouter()

/* ───── 프로필 불러오기 ─────
 * 화면에 들어오면 저장된 정보(auth.member)로 먼저 채우고, 서버에서 최신 정보를 받아 다시 채운다.
 * 이번 방문에서 최신 정보를 받기 전에는 프로필 · 아이디 폼을 잠근다. (오래된 값으로 덮어쓰지 않게)
 * 비밀번호 변경과 탈퇴는 서버가 직접 확인하므로 잠그지 않는다. */
const loading = ref(true)
const loadError = ref('')
const profileReady = ref(false)
const member = computed(() => auth.member)
// Google 로 가입한 회원은 비밀번호가 없어 비밀번호 변경을 보여 주지 않는다.
const isGoogleMember = computed(() => auth.member?.provider === 'GOOGLE')
const followCounts = ref(null)

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  try {
    const me = await auth.fetchMe()
    resetProfileForm()
    profileReady.value = true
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

onMounted(() => {
  resetProfileForm()
  loadProfile()
})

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

// 학교급이 바뀌어 고른 학년이 선택지에 없으면 다시 고르게 한다.
watch(
  () => profile.schoolLevel,
  () => {
    if (profile.grade && !gradeOptions.value.includes(profile.grade)) profile.grade = ''
  },
)

// 포커스가 빠질 때 필드별로 검사한다. (백엔드와 같은 규칙)
const profileValidation = useFormValidation(profile, {
  nickname: () => validateNickname(profile.nickname),
  dailyGoalCount: () => validateDailyGoalCount(profile.dailyGoalCount),
})

/* 닉네임 중복 확인: 입력을 멈추거나 포커스가 빠지면 확인한다. 현재 내 닉네임은 확인하지 않는다. */
const nicknameCheck = useAvailabilityCheck(checkNickname)
const isMyNickname = (nickname) => nickname.trim() === auth.member?.nickname

watch(
  () => profile.nickname,
  (nickname) => {
    if (validateNickname(nickname) || isMyNickname(nickname)) nicknameCheck.reset()
    else nicknameCheck.schedule(nickname.trim())
  },
)

function onNicknameBlur() {
  if (profileValidation.blur('nickname') && !isMyNickname(profile.nickname)) {
    nicknameCheck.run(profile.nickname.trim())
  }
}

const nicknameStatus = computed(() => {
  switch (nicknameCheck.status.value) {
    case 'checking':
      return { type: 'info', text: '확인 중…' }
    case 'available':
      return { type: 'success', text: '사용할 수 있는 닉네임이에요.' }
    case 'failed':
      return { type: 'info', text: '중복 여부를 확인하지 못했어요. 저장할 때 다시 확인할게요.' }
    default:
      return null
  }
})

const profileErrors = computed(() => ({
  ...profileValidation.errors.value,
  nickname:
    profileValidation.errors.value.nickname ||
    (nicknameCheck.status.value === 'taken' ? '이미 사용 중인 닉네임입니다.' : ''),
}))

const PROFILE_FIELD_ORDER = ['nickname', 'dailyGoalCount']

function resetProfileForm() {
  const m = auth.member
  if (!m) return
  profile.nickname = m.nickname
  profile.schoolLevel = m.schoolLevel
  profile.grade = m.grade ?? ''
  profile.targetLevel = m.targetLevel ?? ''
  profile.dailyGoalCount = m.dailyGoalCount
  profileValidation.reset()
  nicknameCheck.reset()
}

/** "되돌리기": 입력값과 함께 오류 · 결과 메시지도 지운다. */
function revertProfileForm() {
  resetProfileForm()
  profileMessage.value = { type: '', text: '' }
}

async function saveProfile() {
  if (!profileReady.value) return
  profileMessage.value = { type: '', text: '' }
  profileValidation.validateAll()

  const nickname = profile.nickname.trim()
  profileSaving.value = true
  if (!profileValidation.errors.value.nickname && !isMyNickname(nickname)) {
    await nicknameCheck.run(nickname)
  }
  const firstError = PROFILE_FIELD_ORDER.find((name) => profileErrors.value[name])
  if (firstError) {
    focusField(firstError)
    profileSaving.value = false
    return
  }

  try {
    const { data } = await updateMe({
      nickname,
      schoolLevel: profile.schoolLevel,
      // 비운 학년 · 학습 목표는 '' 로 보내 지운다. (서버가 NULL 로 저장 · null 을 보내면 기존 값이 남는다)
      grade: profile.grade,
      targetLevel: profile.targetLevel.trim(),
      dailyGoalCount: Number(profile.dailyGoalCount),
    })
    auth.member = data
    resetProfileForm()
    profileMessage.value = { type: 'success', text: '회원 정보가 수정되었어요.' }
  } catch (error) {
    const message = getErrorMessage(error, '수정하지 못했어요.')
    const field = getErrorField(error)
    if (field && profileValidation.setServerError(field, message)) {
      focusField(field)
    } else {
      profileMessage.value = { type: 'error', text: message }
    }
  } finally {
    profileSaving.value = false
  }
}

/* ───── 아이디 설정 ─────
 * 아이디 없이 가입한 회원(아이디 도입 전 가입)이 한 번만 정할 수 있다. Google 가입 회원에게는 보여 주지 않는다. */
const loginIdForm = reactive({ loginId: '' })
const loginIdSaving = ref(false)
const loginIdMessage = ref({ type: '', text: '' })
// 방금 설정했으면 카드를 바로 없애지 않고 완료 메시지를 보여 준다.
const loginIdJustSet = ref(false)
const showLoginIdCard = computed(
  () => !isGoogleMember.value && (!auth.member?.loginId || loginIdJustSet.value),
)

const loginIdValidation = useFormValidation(loginIdForm, {
  loginId: () => validateLoginId(loginIdForm.loginId),
})
const loginIdCheck = useAvailabilityCheck(checkLoginId)

watch(
  () => loginIdForm.loginId,
  (loginId) => {
    if (validateLoginId(loginId)) loginIdCheck.reset()
    else loginIdCheck.schedule(loginId.trim())
  },
)

function onLoginIdBlur() {
  if (loginIdValidation.blur('loginId')) loginIdCheck.run(loginIdForm.loginId.trim())
}

const loginIdStatus = computed(() => {
  switch (loginIdCheck.status.value) {
    case 'checking':
      return { type: 'info', text: '확인 중…' }
    case 'available':
      return { type: 'success', text: '사용할 수 있는 아이디예요.' }
    case 'failed':
      return { type: 'info', text: '중복 여부를 확인하지 못했어요. 저장할 때 다시 확인할게요.' }
    default:
      return null
  }
})
const loginIdError = computed(
  () =>
    loginIdValidation.errors.value.loginId ||
    (loginIdCheck.status.value === 'taken' ? '이미 사용 중인 아이디입니다.' : ''),
)

async function saveLoginId() {
  if (!profileReady.value) return
  loginIdMessage.value = { type: '', text: '' }
  loginIdValidation.validateAll()

  const loginId = loginIdForm.loginId.trim()
  loginIdSaving.value = true
  if (!loginIdValidation.errors.value.loginId) await loginIdCheck.run(loginId)
  if (loginIdError.value) {
    focusField('loginId')
    loginIdSaving.value = false
    return
  }
  if (!window.confirm(`아이디를 "${loginId}"(으)로 정할까요?\n한 번 정하면 바꿀 수 없어요.`)) {
    loginIdSaving.value = false
    return
  }

  try {
    const { data } = await setLoginId(loginId)
    loginIdJustSet.value = true
    auth.member = data
  } catch (error) {
    const message = getErrorMessage(error, '아이디를 설정하지 못했어요.')
    if (
      getErrorField(error) === 'loginId' &&
      loginIdValidation.setServerError('loginId', message)
    ) {
      focusField('loginId')
    } else {
      loginIdMessage.value = { type: 'error', text: message }
    }
  } finally {
    loginIdSaving.value = false
  }
}

/* ───── 비밀번호 변경 ───── */
const passwordForm = reactive({ currentPassword: '', newPassword: '', newPasswordConfirm: '' })
const passwordSaving = ref(false)
const passwordMessage = ref({ type: '', text: '' })

const passwordValidation = useFormValidation(passwordForm, {
  currentPassword: () => (passwordForm.currentPassword ? '' : '현재 비밀번호를 입력해 주세요.'),
  newPassword: () => validateNewPassword(passwordForm.newPassword),
  newPasswordConfirm: () => {
    if (!passwordForm.newPasswordConfirm) return '새 비밀번호를 한 번 더 입력해 주세요.'
    return passwordForm.newPassword === passwordForm.newPasswordConfirm
      ? ''
      : '새 비밀번호가 일치하지 않습니다.'
  },
})

// 확인란은 입력하는 동안 일치 여부를 바로 보여 준다.
const passwordsDiffer = computed(
  () =>
    !!passwordForm.newPasswordConfirm &&
    passwordForm.newPassword !== passwordForm.newPasswordConfirm,
)
const passwordErrors = computed(() => ({
  ...passwordValidation.errors.value,
  newPasswordConfirm: passwordsDiffer.value
    ? '새 비밀번호가 일치하지 않습니다.'
    : passwordValidation.errors.value.newPasswordConfirm,
}))
const confirmStatus = computed(() =>
  passwordForm.newPasswordConfirm && !passwordsDiffer.value
    ? { type: 'success', text: '비밀번호가 일치해요.' }
    : null,
)

const PASSWORD_FIELD_ORDER = ['currentPassword', 'newPassword', 'newPasswordConfirm']

async function changePassword() {
  passwordMessage.value = { type: '', text: '' }
  passwordValidation.validateAll()
  const firstError = PASSWORD_FIELD_ORDER.find((name) => passwordErrors.value[name])
  if (firstError) {
    focusField(firstError)
    return
  }

  passwordSaving.value = true
  try {
    await updateMe({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    Object.assign(passwordForm, { currentPassword: '', newPassword: '', newPasswordConfirm: '' })
    passwordValidation.reset()
    passwordMessage.value = { type: 'success', text: '비밀번호가 변경되었어요.' }
  } catch (error) {
    const message = getErrorMessage(error, '변경하지 못했어요.')
    const field = getErrorField(error)
    if (field && passwordValidation.setServerError(field, message)) {
      focusField(field)
    } else {
      passwordMessage.value = { type: 'error', text: message }
    }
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
    '정말 탈퇴하시겠어요?\n탈퇴하면 로그아웃되고, 작성한 글과 댓글은 "탈퇴한 회원"으로 표시돼요.\n나중에 다시 로그인하면 이메일 인증을 거쳐 계정을 복구할 수 있어요.',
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
      <!-- 저장된 정보는 있지만 최신 정보를 불러오지 못했을 때: 수정은 잠그고 다시 시도하게 한다. -->
      <div v-if="loadError" class="alert alert-error load-warning" role="alert">
        <p>최신 회원 정보를 불러오지 못해 수정할 수 없어요. {{ loadError }}</p>
        <button class="btn btn-secondary" type="button" :disabled="loading" @click="loadProfile">
          {{ loading ? '불러오는 중…' : '다시 시도' }}
        </button>
      </div>

      <!-- 프로필 요약 -->
      <div class="card summary">
        <div class="avatar" aria-hidden="true">{{ member.nickname.charAt(0) }}</div>
        <div class="summary-body">
          <p class="nickname">{{ member.nickname }}</p>
          <p class="meta">
            {{ member.name }} · {{ member.email }}
            <span v-if="member.loginId"> · 아이디 {{ member.loginId }}</span>
          </p>
          <p class="meta">
            {{ member.schoolLevel }} {{ member.grade ?? '' }}
            <span v-if="member.targetLevel"> · 목표: {{ member.targetLevel }}</span>
            · 하루 {{ member.dailyGoalCount }}문항
          </p>
          <p class="follow-counts">
            <template v-if="followCounts">
              <RouterLink :to="{ name: 'my-follows', query: { type: 'follower' } }">
                <strong>{{ followCounts.follower }}</strong> 팔로워
              </RouterLink>
              <RouterLink :to="{ name: 'my-follows', query: { type: 'following' } }">
                <strong>{{ followCounts.following }}</strong> 팔로잉
              </RouterLink>
            </template>
            <RouterLink :to="{ name: 'my-likes' }" class="likes-link">
              <span aria-hidden="true">♥</span> 좋아요한 글
            </RouterLink>
          </p>
        </div>
      </div>

      <!-- 프로필 · 학습 목표 수정 -->
      <div class="card">
        <h2 class="section-title">
          프로필 · 학습 목표
          <span v-if="loading" class="loading-hint" role="status">불러오는 중…</span>
        </h2>
        <form class="form" novalidate @submit.prevent="saveProfile">
          <fieldset class="form-lock" :disabled="!profileReady">
            <div class="form-row">
              <FormField id="email" v-slot="{ aria }" label="이메일">
                <input v-bind="aria" class="input" :value="member.email" disabled />
              </FormField>
              <FormField
                id="nickname"
                v-slot="{ aria, invalid }"
                label="닉네임"
                :error="profileErrors.nickname"
                :status="nicknameStatus"
              >
                <input
                  v-bind="aria"
                  v-model="profile.nickname"
                  class="input"
                  :class="{ invalid }"
                  autocomplete="nickname"
                  :maxlength="NICKNAME_MAX_LENGTH"
                  @blur="onNicknameBlur"
                />
              </FormField>
            </div>

            <div class="form-row">
              <FormField id="schoolLevel" v-slot="{ aria }" label="학교급">
                <select v-bind="aria" v-model="profile.schoolLevel" class="input">
                  <option v-for="level in SCHOOL_LEVELS" :key="level" :value="level">
                    {{ level }}
                  </option>
                </select>
              </FormField>
              <FormField id="grade" v-slot="{ aria }" label="학년" optional>
                <select v-bind="aria" v-model="profile.grade" class="input">
                  <option value="">선택해 주세요</option>
                  <option v-for="grade in gradeOptions" :key="grade" :value="grade">
                    {{ grade }}
                  </option>
                </select>
              </FormField>
            </div>

            <div class="form-row">
              <FormField id="targetLevel" v-slot="{ aria }" label="학습 목표" optional>
                <input
                  v-bind="aria"
                  v-model="profile.targetLevel"
                  class="input"
                  maxlength="100"
                  placeholder="예: 내신 1등급"
                />
              </FormField>
              <FormField
                id="dailyGoalCount"
                v-slot="{ aria, invalid }"
                label="하루 목표 문항 수"
                :error="profileErrors.dailyGoalCount"
              >
                <input
                  v-bind="aria"
                  v-model.number="profile.dailyGoalCount"
                  class="input"
                  :class="{ invalid }"
                  type="number"
                  inputmode="numeric"
                  min="1"
                  max="100"
                  @blur="profileValidation.blur('dailyGoalCount')"
                />
              </FormField>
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
              <button class="btn btn-secondary" type="button" @click="revertProfileForm">
                되돌리기
              </button>
              <button class="btn btn-primary" type="submit" :disabled="profileSaving">
                {{ profileSaving ? '저장 중…' : '저장' }}
              </button>
            </div>
          </fieldset>
        </form>
      </div>

      <!-- 아이디 설정 (아이디 없이 가입한 회원만) -->
      <div v-if="showLoginIdCard" class="card">
        <h2 class="section-title">아이디 설정</h2>
        <p v-if="loginIdJustSet" class="alert alert-success" role="status">
          아이디가 <strong>{{ member.loginId }}</strong
          >(으)로 설정되었어요. 이제 이메일 대신 아이디로도 로그인할 수 있어요.
        </p>
        <form v-else class="form" novalidate @submit.prevent="saveLoginId">
          <fieldset class="form-lock" :disabled="!profileReady">
            <FormField
              id="loginId"
              v-slot="{ aria, invalid }"
              label="아이디"
              :error="loginIdError"
              :status="loginIdStatus"
              hint="이메일 대신 로그인에 쓸 수 있어요. 영문 소문자로 시작하는 4~20자 (영문 소문자 · 숫자 · 밑줄). 한 번 정하면 바꿀 수 없어요."
            >
              <input
                v-bind="aria"
                v-model="loginIdForm.loginId"
                class="input"
                :class="{ invalid }"
                type="text"
                autocomplete="username"
                autocapitalize="none"
                spellcheck="false"
                :maxlength="LOGIN_ID_MAX_LENGTH"
                @blur="onLoginIdBlur"
              />
            </FormField>

            <p v-if="loginIdMessage.text" class="alert alert-error" role="alert">
              {{ loginIdMessage.text }}
            </p>

            <div class="actions">
              <button class="btn btn-primary" type="submit" :disabled="loginIdSaving">
                {{ loginIdSaving ? '저장 중…' : '아이디 설정' }}
              </button>
            </div>
          </fieldset>
        </form>
      </div>

      <!-- 비밀번호 변경 -->
      <div v-if="isGoogleMember" class="card">
        <h2 class="section-title">로그인 방식</h2>
        <p class="meta">
          Google 계정({{ member.email }})으로 로그인하는 회원이에요. 비밀번호가 없어서 비밀번호
          변경은 사용할 수 없어요.
        </p>
      </div>
      <div v-else class="card">
        <h2 class="section-title">비밀번호 변경</h2>
        <form class="form" novalidate @submit.prevent="changePassword">
          <FormField
            id="currentPassword"
            v-slot="{ aria, invalid }"
            label="현재 비밀번호"
            :error="passwordErrors.currentPassword"
          >
            <PasswordInput
              v-bind="aria"
              v-model="passwordForm.currentPassword"
              :invalid="invalid"
              autocomplete="current-password"
              caps-lock-hint
              @blur="passwordValidation.blur('currentPassword')"
            />
          </FormField>

          <FormField
            id="newPassword"
            label="새 비밀번호"
            :error="passwordErrors.newPassword"
            described-by="newPassword-rules"
          >
            <template #default="{ aria, invalid }">
              <PasswordInput
                v-bind="aria"
                v-model="passwordForm.newPassword"
                :invalid="invalid"
                autocomplete="new-password"
                caps-lock-hint
                @blur="passwordValidation.blur('newPassword')"
              />
            </template>
            <template #below>
              <PasswordRules id="newPassword-rules" :password="passwordForm.newPassword" />
            </template>
          </FormField>

          <FormField
            id="newPasswordConfirm"
            v-slot="{ aria, invalid }"
            label="새 비밀번호 확인"
            :error="passwordErrors.newPasswordConfirm"
            :status="confirmStatus"
          >
            <PasswordInput
              v-bind="aria"
              v-model="passwordForm.newPasswordConfirm"
              :invalid="invalid"
              autocomplete="new-password"
              @blur="passwordValidation.blur('newPasswordConfirm')"
            />
          </FormField>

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
          <p class="meta">탈퇴해도 다시 로그인하면 이메일 인증을 거쳐 계정을 복구할 수 있어요.</p>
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

.likes-link span {
  color: var(--color-danger);
}

.follow-counts strong {
  color: var(--color-text);
}

.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.loading-hint {
  margin-left: 8px;
  font-size: 13px;
  font-weight: 400;
  color: var(--color-text-sub);
}

/* 폼 잠금용 fieldset: 기본 테두리 · 여백 없이 form 의 세로 배치를 그대로 따른다. */
.form-lock {
  display: contents;
  margin: 0;
  padding: 0;
  border: 0;
  min-width: 0;
}

.load-warning {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.load-warning p {
  margin: 0;
}

.load-warning .btn {
  flex-shrink: 0;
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
