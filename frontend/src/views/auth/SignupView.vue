<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  checkEmail,
  checkLoginId,
  checkNickname,
  sendSignupCode,
  signup,
  verifySignupCode,
} from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import {
  getErrorField,
  getErrorMessage,
  getSuspendedMessage,
  isSuspendedAccountError,
  isWithdrawnPasswordAccountError,
} from '@/utils/error'
import { readGoogleEmail } from '@/utils/googleToken'
import { safeRedirect } from '@/utils/redirect'
import { useAvailabilityCheck } from '@/composables/useAvailabilityCheck'
import { useCountdown } from '@/composables/useCountdown'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import { useLoginWithEmail } from '@/composables/useLoginWithEmail'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'
import PasswordRules from '@/components/member/PasswordRules.vue'
import TermsModal from '@/components/auth/TermsModal.vue'
import GoogleButton from '@/components/auth/GoogleButton.vue'
import RestoreAccountModal from '@/components/auth/RestoreAccountModal.vue'
import EmailLoginNotice from '@/components/auth/EmailLoginNotice.vue'
import {
  SCHOOL_LEVELS,
  GRADES_BY_SCHOOL,
  EMAIL_CODE_LENGTH,
  EMAIL_TAKEN_NOTICE,
  EMAIL_MAX_LENGTH,
  LOGIN_ID_MAX_LENGTH,
  NAME_MAX_LENGTH,
  NICKNAME_MAX_LENGTH,
  validateDailyGoalCount,
  validateEmail,
  validateEmailCode,
  validateLoginId,
  validateName,
  validateNewPassword,
  validateNickname,
} from '@/constants/member'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

// 가입 전에 가려던 페이지 (로그인 화면과 같은 redirect 쿼리)
const redirect = computed(() => safeRedirect(route.query.redirect))
const loginLink = computed(() => ({
  name: 'login',
  query: redirect.value ? { redirect: redirect.value } : {},
}))

const form = reactive({
  email: '',
  emailCode: '',
  loginId: '',
  password: '',
  passwordConfirm: '',
  name: '',
  nickname: '',
  schoolLevel: '',
  grade: '',
  targetLevel: '',
  dailyGoalCount: 5,
  agreeTerms: false,
  agreePrivacy: false,
})
const loading = ref(false)
const formError = ref('')

/* ───── Google 계정으로 가입 ─────
 * Google 계정을 고르면(auth.pendingGoogle) 같은 폼이 "추가 정보만 입력" 모드로 바뀐다.
 * 이메일은 Google 값으로 고정되고 아이디 · 비밀번호 칸은 사라진다. (Google 회원은 Google 버튼으로 로그인한다) */
const google = computed(() => auth.pendingGoogle)

watch(
  google,
  (profile) => {
    if (!profile) return
    form.email = profile.email
    if (!form.name) form.name = profile.name ?? ''
    form.loginId = ''
    form.password = ''
    form.passwordConfirm = ''
  },
  { immediate: true },
)

/* ───── 이메일을 채운 로그인 화면으로 보내기 ─────
 * - 이미 가입된 이메일 (활성 · 탈퇴 구분 없이 같은 안내)
 * - Google 로 들어왔는데 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정이 있을 때 */
const { goToLoginWithEmail } = useLoginWithEmail()
// Google 로그인 · 가입이 탈퇴한 이메일 계정 때문에 막혔을 때의 안내: { message, email }
const googleNotice = ref(null)

function loginWithEmail(email) {
  goToLoginWithEmail(email, { redirect: redirect.value })
}

/** 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정 안내를 보여 준다. */
function showWithdrawnPasswordAccount(error, email) {
  googleNotice.value = { message: getErrorMessage(error), email }
}

async function onGoogleCredential(idToken) {
  formError.value = ''
  googleNotice.value = null
  loading.value = true
  try {
    // 이미 가입한 Google 계정이면 바로 로그인된다. 처음이면 이 화면에서 이어서 가입한다.
    // 탈퇴한 계정이면 복구 모달에서 가입한 이메일로 인증번호를 받아 복구한다.
    const result = await auth.loginWithGoogle(idToken)
    if (result === 'new') return
    if (result === 'withdrawn') {
      googleRestore.idToken = idToken
      googleRestore.open = true
      return
    }
    router.replace(redirect.value ?? '/')
  } catch (error) {
    if (isWithdrawnPasswordAccountError(error)) {
      showWithdrawnPasswordAccount(error, readGoogleEmail(idToken))
      return
    }
    formError.value = isSuspendedAccountError(error)
      ? getSuspendedMessage(error)
      : getErrorMessage(error, 'Google 계정을 확인하지 못했어요.')
  } finally {
    loading.value = false
  }
}

// 탈퇴한 Google 계정 복구 모달
const googleRestore = reactive({ open: false, idToken: '' })

function cancelGoogleSignup() {
  auth.cancelGoogleSignup()
  form.email = ''
  formError.value = ''
}

// 가입을 마치지 않고 화면을 떠나면 고른 Google 계정은 잊는다.
onBeforeUnmount(() => auth.cancelGoogleSignup())

/* ───── 이메일 인증 ─────
 * 이메일로 받은 6자리 인증번호를 확인해야 가입할 수 있다. (Google 가입은 Google 이 이메일을 확인해 주므로 생략)
 * 인증한 뒤 이메일을 바꾸면 다시 인증해야 한다. */
const verification = reactive({ sentTo: '', verifiedEmail: '', sending: false, verifying: false })
const resendTimer = useCountdown()
const codeSent = computed(() => !!verification.sentTo && verification.sentTo === form.email.trim())
// 서버(인증번호 받기 · 가입)가 "이미 가입된 이메일" 이라고 답한 이메일. 중복 확인 결과와 같은 안내를 보여 준다.
const serverTakenEmail = ref('')
const emailTaken = computed(
  () =>
    !google.value &&
    (emailCheck.status.value === 'taken' ||
      (!!serverTakenEmail.value && serverTakenEmail.value === form.email.trim())),
)

/** 서버가 이메일 중복(409, field = email)으로 답했는지 */
function isEmailTakenError(error) {
  return error?.response?.status === 409 && getErrorField(error) === 'email'
}

const emailVerified = computed(
  () => !!verification.verifiedEmail && verification.verifiedEmail === form.email.trim(),
)

// 인증번호를 보낸 뒤 이메일을 바꾸면 받은 번호는 그 이메일에 쓸 수 없으므로 비운다.
watch(
  () => form.email,
  (email) => {
    if (verification.sentTo && email.trim() !== verification.sentTo) {
      verification.sentTo = ''
      form.emailCode = ''
      resendTimer.stop()
    }
  },
)

const sendCodeLabel = computed(() => {
  if (verification.sending) return '보내는 중…'
  if (resendTimer.remaining.value > 0) return `다시 받기 (${resendTimer.remaining.value}초)`
  return codeSent.value ? '다시 받기' : '인증번호 받기'
})

async function sendCode() {
  if (!touch('email')) {
    focusField('email')
    return
  }
  const email = form.email.trim()
  if ((await emailCheck.run(email)) === 'taken') {
    focusField('email')
    return
  }
  verification.sending = true
  try {
    const { data } = await sendSignupCode(email)
    verification.sentTo = email
    form.emailCode = ''
    resendTimer.start(data.resendIn)
    // 인증번호 칸은 보낸 뒤에야 잠금이 풀리므로 화면이 바뀐 다음 이동한다.
    await nextTick()
    focusField('emailCode')
  } catch (error) {
    // 보내기 실패는 이메일 아래에 보여 준다. (인증번호 칸에는 "받아 주세요" 안내가 떠 있음)
    // 이미 가입된 이메일이면 중복 확인과 같은 안내(로그인하기)를, 그 밖(1분 제한 · 메일 오류)은 서버 메시지를 보여 준다.
    if (isEmailTakenError(error)) serverTakenEmail.value = email
    else setServerError('email', getErrorMessage(error, '인증번호를 보내지 못했어요.'))
    focusField('email')
  } finally {
    verification.sending = false
  }
}

/** @returns 인증에 성공하면 true */
async function verifyCode() {
  const formatError = validateEmailCode(form.emailCode)
  if (formatError) {
    setServerError('emailCode', formatError)
    focusField('emailCode')
    return false
  }
  verification.verifying = true
  try {
    await verifySignupCode(verification.sentTo, form.emailCode)
    verification.verifiedEmail = verification.sentTo
    resendTimer.stop()
    return true
  } catch (error) {
    setServerError('emailCode', getErrorMessage(error, '인증번호를 확인하지 못했어요.'))
    focusField('emailCode')
    return false
  } finally {
    verification.verifying = false
  }
}

const emailCodeStatus = computed(() => {
  if (emailVerified.value) return { type: 'success', text: '이메일 인증이 완료됐어요.' }
  if (codeSent.value)
    return {
      type: 'info',
      text: `${verification.sentTo} 로 인증번호를 보냈어요. 5분 안에 입력하고 확인을 눌러 주세요.`,
    }
  return null
})

/* ───── 학교급 · 학년 ───── */
const gradeOptions = computed(() => GRADES_BY_SCHOOL[form.schoolLevel] ?? [])

// 학교급이 바뀌어 고른 학년이 선택지에 없으면 다시 고르게 한다.
watch(
  () => form.schoolLevel,
  () => {
    if (!gradeOptions.value.includes(form.grade)) form.grade = ''
  },
)

/* ───── 필드별 검증 (백엔드와 같은 규칙). 포커스가 빠질 때 검사하고, 그 뒤로는 입력할 때마다 다시 검사한다. ───── */
const { errors, blur, touch, validateAll, setServerError } = useFormValidation(form, {
  // Google 가입은 이메일이 Google 값으로 고정되고 아이디 · 비밀번호가 없다.
  email: () => (google.value ? '' : validateEmail(form.email)),
  emailCode: () => {
    if (google.value || emailVerified.value) return ''
    if (!codeSent.value) return '인증번호를 받아 이메일을 인증해 주세요.'
    // 번호를 받은 직후 빈 칸에는 오류를 띄우지 않는다. (빈 채로 가입을 누르면 onSubmit 이 알려 준다)
    return form.emailCode ? validateEmailCode(form.emailCode) : ''
  },
  loginId: () => (google.value ? '' : validateLoginId(form.loginId)),
  password: () => (google.value ? '' : validateNewPassword(form.password)),
  passwordConfirm: () => {
    if (google.value) return ''
    if (!form.passwordConfirm) return '비밀번호를 한 번 더 입력해 주세요.'
    return form.password === form.passwordConfirm ? '' : '비밀번호가 일치하지 않습니다.'
  },
  name: () => validateName(form.name),
  nickname: () => validateNickname(form.nickname),
  schoolLevel: () => (form.schoolLevel ? '' : '학교급을 선택해 주세요.'),
  dailyGoalCount: () => validateDailyGoalCount(form.dailyGoalCount),
  agreeTerms: () =>
    form.agreeTerms && form.agreePrivacy ? '' : '이용약관과 개인정보 수집에 동의해 주세요.',
})

/* ───── 이메일 · 아이디 · 닉네임 중복 확인: 입력을 멈추거나 포커스가 빠지면 자동으로 확인한다. ───── */
const emailCheck = useAvailabilityCheck(checkEmail)
const loginIdCheck = useAvailabilityCheck(checkLoginId)
const nicknameCheck = useAvailabilityCheck(checkNickname)

watch(
  () => form.email,
  (email) => {
    if (google.value || validateEmail(email)) emailCheck.reset()
    else emailCheck.schedule(email.trim())
  },
)
watch(
  () => form.loginId,
  (loginId) => {
    if (google.value || validateLoginId(loginId)) loginIdCheck.reset()
    else loginIdCheck.schedule(loginId.trim())
  },
)
watch(
  () => form.nickname,
  (nickname) => {
    if (validateNickname(nickname)) nicknameCheck.reset()
    else nicknameCheck.schedule(nickname.trim())
  },
)

function onEmailBlur() {
  if (blur('email')) emailCheck.run(form.email.trim())
}
function onLoginIdBlur() {
  if (blur('loginId')) loginIdCheck.run(form.loginId.trim())
}
function onNicknameBlur() {
  if (blur('nickname')) nicknameCheck.run(form.nickname.trim())
}

const CHECK_FAILED_TEXT = '중복 여부를 확인하지 못했어요. 가입할 때 다시 확인할게요.'

function checkStatus(check, availableText) {
  switch (check.status.value) {
    case 'checking':
      return { type: 'info', text: '확인 중…' }
    case 'available':
      return { type: 'success', text: availableText }
    case 'failed':
      return { type: 'info', text: CHECK_FAILED_TEXT }
    default:
      return null
  }
}
const emailStatus = computed(() => checkStatus(emailCheck, '사용할 수 있는 이메일이에요.'))
const loginIdStatus = computed(() => checkStatus(loginIdCheck, '사용할 수 있는 아이디예요.'))
const nicknameStatus = computed(() => checkStatus(nicknameCheck, '사용할 수 있는 닉네임이에요.'))

/** 화면에 표시할 오류: 형식 오류 · 서버 오류 · 중복 확인 결과를 합친다. */
const fieldErrors = computed(() => ({
  ...errors.value,
  // 활성 계정이든 탈퇴 계정이든 같은 안내를 보여 준다. (탈퇴 여부는 본인 확인 전에는 알려 주지 않는다)
  email: errors.value.email || (emailTaken.value ? EMAIL_TAKEN_NOTICE : ''),
  loginId:
    errors.value.loginId ||
    (loginIdCheck.status.value === 'taken' ? '이미 사용 중인 아이디입니다.' : ''),
  nickname:
    errors.value.nickname ||
    (nicknameCheck.status.value === 'taken' ? '이미 사용 중인 닉네임입니다.' : ''),
}))

// 비밀번호 확인란은 입력하는 동안 일치 여부를 바로 보여 준다.
const confirmStatus = computed(() => {
  if (!form.passwordConfirm || form.password !== form.passwordConfirm) return null
  return { type: 'success', text: '비밀번호가 일치해요.' }
})
const confirmError = computed(() => {
  if (form.passwordConfirm && form.password !== form.passwordConfirm)
    return '비밀번호가 일치하지 않습니다.'
  return fieldErrors.value.passwordConfirm
})

/* ───── 약관 ───── */
const termsModal = reactive({ open: false, type: 'terms' })
function openTerms(type) {
  termsModal.type = type
  termsModal.open = true
}

/* ───── 제출 ───── */
// 화면에 놓인 순서 = 첫 번째 오류 필드를 찾는 순서 (값은 입력 요소의 id)
const FIELD_ORDER = [
  'email',
  'emailCode',
  'loginId',
  'password',
  'passwordConfirm',
  'name',
  'nickname',
  'schoolLevel',
  'dailyGoalCount',
  'agreeTerms',
]

// 서버가 알려 준 필드 이름 중 이 화면의 입력란 이름과 다른 것
const SERVER_FIELD_ALIASES = { termsAgreed: 'agreeTerms', code: 'emailCode' }

function focusFirstError() {
  const first = FIELD_ORDER.find(
    (name) => (name === 'passwordConfirm' ? confirmError.value : fieldErrors.value[name]) !== '',
  )
  // 인증번호를 아직 받지 않았으면 입력란이 잠겨 있으므로 "인증번호 받기" 버튼으로 이동한다.
  if (first) focusField(first === 'emailCode' && !codeSent.value ? 'sendEmailCode' : first)
  return !!first
}

async function onSubmit() {
  formError.value = ''
  googleNotice.value = null
  // 인증번호를 입력해 두고 확인을 누르지 않았으면 가입하면서 확인한다.
  if (
    !google.value &&
    codeSent.value &&
    !emailVerified.value &&
    !validateEmailCode(form.emailCode)
  ) {
    loading.value = true
    const verified = await verifyCode()
    loading.value = false
    if (!verified) return
  }
  validateAll()
  if (!google.value && codeSent.value && !emailVerified.value) {
    setServerError(
      'emailCode',
      validateEmailCode(form.emailCode) || '확인 버튼을 눌러 이메일 인증을 완료해 주세요.',
    )
  }

  // 아직 중복 확인이 끝나지 않았으면 결과를 기다린 뒤 판단한다.
  const email = form.email.trim()
  const loginId = form.loginId.trim()
  const nickname = form.nickname.trim()
  loading.value = true
  await Promise.all([
    errors.value.email || google.value ? null : emailCheck.run(email),
    errors.value.loginId || google.value ? null : loginIdCheck.run(loginId),
    errors.value.nickname ? null : nicknameCheck.run(nickname),
  ])
  if (focusFirstError()) {
    loading.value = false
    return
  }

  const profile = {
    name: form.name.trim(),
    nickname,
    schoolLevel: form.schoolLevel,
    grade: form.grade || null,
    targetLevel: form.targetLevel.trim() || null,
    dailyGoalCount: Number(form.dailyGoalCount),
    termsAgreed: form.agreeTerms && form.agreePrivacy,
  }
  const afterSignup = () => redirect.value ?? { name: 'home', query: { welcome: '1' } }

  try {
    if (google.value) {
      // Google 가입은 가입과 동시에 로그인된다.
      await auth.signupWithGoogle(profile)
      router.replace(afterSignup())
      return
    }
    await signup({ email, loginId, password: form.password, ...profile })
  } catch (error) {
    const message = getErrorMessage(error, '회원가입에 실패했어요.')
    if (google.value && error?.response?.status === 401) {
      // Google 인증이 만료됐거나(약 1시간) 유효하지 않다. 입력한 내용은 두고 Google 계정만 다시 고르게 한다.
      cancelGoogleSignup()
      formError.value = `${message} Google 버튼을 다시 눌러 주세요.`
      loading.value = false
      return
    }
    if (google.value && isWithdrawnPasswordAccountError(error)) {
      showWithdrawnPasswordAccount(error, google.value.email)
      loading.value = false
      return
    }
    if (!google.value && isEmailTakenError(error)) {
      serverTakenEmail.value = email
      focusField('email')
      loading.value = false
      return
    }
    const serverField = getErrorField(error)
    const field = SERVER_FIELD_ALIASES[serverField] ?? serverField
    // 인증한 지 30분이 지나 서버가 인증을 받지 않으면 처음부터 다시 받게 한다.
    if (field === 'emailCode') {
      verification.verifiedEmail = ''
      verification.sentTo = ''
      form.emailCode = ''
    }
    // 이메일 중복처럼 특정 필드의 문제면 그 필드 아래에 표시하고 그곳으로 이동한다.
    if (field && setServerError(field, message)) {
      focusField(field)
    } else {
      formError.value = message
    }
    loading.value = false
    return
  }

  // 가입에 성공하면 바로 로그인한다. 가려던 페이지가 있으면 그곳으로, 없으면 홈에서 환영 메시지를 보여 준다.
  // 자동 로그인만 실패하면 로그인 페이지로 안내한다.
  try {
    await auth.login(email, form.password)
    router.replace(afterSignup())
  } catch {
    router.replace({
      name: 'login',
      query: { signup: 'done', ...(redirect.value ? { redirect: redirect.value } : {}) },
    })
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="card auth-card">
    <h1 class="page-title">회원가입</h1>
    <p class="page-desc">학습 목표를 정하고 오답의 원인까지 함께 찾아봐요.</p>

    <GoogleButton
      v-if="!google"
      text="signup_with"
      divider-text="또는 이메일로 가입"
      @credential="onGoogleCredential"
    />
    <div v-else class="alert alert-info google-notice" role="status">
      <span>
        Google 계정 <strong>{{ google.email }}</strong> 으로 가입해요. 아래 정보만 입력하면 끝나요.
      </span>
      <button type="button" class="btn-link" @click="cancelGoogleSignup">다른 방법으로 가입</button>
    </div>

    <form class="form" novalidate @submit.prevent="onSubmit">
      <FormField
        id="email"
        label="이메일"
        required
        :error="fieldErrors.email"
        :status="emailStatus"
      >
        <template #default="{ aria, invalid }">
          <div class="input-action">
            <input
              v-bind="aria"
              v-model="form.email"
              class="input"
              :class="{ invalid }"
              type="email"
              autocomplete="email"
              :maxlength="EMAIL_MAX_LENGTH"
              placeholder="example@resolve.com"
              :disabled="!!google"
              @blur="onEmailBlur"
            />
            <button
              v-if="!google"
              id="sendEmailCode"
              type="button"
              class="btn btn-secondary"
              :disabled="verification.sending || resendTimer.remaining.value > 0 || emailVerified"
              @click="sendCode"
            >
              {{ sendCodeLabel }}
            </button>
          </div>
        </template>
        <template #after>
          <button
            v-if="emailTaken && !errors.email"
            type="button"
            class="btn btn-secondary login-action"
            @click="loginWithEmail(form.email.trim())"
          >
            로그인하기
          </button>
        </template>
      </FormField>

      <FormField
        v-if="!google"
        id="emailCode"
        v-slot="{ aria, invalid }"
        label="인증번호"
        required
        :error="fieldErrors.emailCode"
        :status="emailCodeStatus"
      >
        <div class="input-action">
          <input
            v-bind="aria"
            v-model.trim="form.emailCode"
            class="input"
            :class="{ invalid }"
            type="text"
            inputmode="numeric"
            autocomplete="one-time-code"
            :maxlength="EMAIL_CODE_LENGTH"
            :placeholder="codeSent ? '6자리 숫자' : '먼저 인증번호를 받아 주세요'"
            :disabled="!codeSent || emailVerified"
            @keydown.enter.prevent="verifyCode"
          />
          <button
            type="button"
            class="btn btn-secondary"
            :disabled="!codeSent || emailVerified || verification.verifying"
            @click="verifyCode"
          >
            {{ verification.verifying ? '확인 중…' : emailVerified ? '인증 완료' : '확인' }}
          </button>
        </div>
      </FormField>

      <FormField
        v-if="!google"
        id="loginId"
        v-slot="{ aria, invalid }"
        label="아이디"
        required
        :error="fieldErrors.loginId"
        :status="loginIdStatus"
        hint="이메일 대신 로그인에 쓸 수 있어요. 영문 소문자로 시작하는 4~20자 (영문 소문자 · 숫자 · 밑줄)"
      >
        <input
          v-bind="aria"
          v-model="form.loginId"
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

      <FormField
        v-if="!google"
        id="password"
        label="비밀번호"
        required
        :error="fieldErrors.password"
        described-by="password-rules"
      >
        <template #default="{ aria, invalid }">
          <PasswordInput
            v-bind="aria"
            v-model="form.password"
            :invalid="invalid"
            autocomplete="new-password"
            caps-lock-hint
            @blur="blur('password')"
          />
        </template>
        <template #below>
          <PasswordRules id="password-rules" :password="form.password" />
        </template>
      </FormField>

      <FormField
        v-if="!google"
        id="passwordConfirm"
        v-slot="{ aria, invalid }"
        label="비밀번호 확인"
        required
        :error="confirmError"
        :status="confirmStatus"
      >
        <PasswordInput
          v-bind="aria"
          v-model="form.passwordConfirm"
          :invalid="invalid"
          autocomplete="new-password"
          @blur="blur('passwordConfirm')"
        />
      </FormField>

      <div class="form-row">
        <FormField
          id="name"
          v-slot="{ aria, invalid }"
          label="이름"
          required
          :error="fieldErrors.name"
          hint="본인 확인용이에요. 다른 회원에게는 닉네임만 보여요."
        >
          <input
            v-bind="aria"
            v-model="form.name"
            class="input"
            :class="{ invalid }"
            autocomplete="name"
            :maxlength="NAME_MAX_LENGTH"
            @blur="blur('name')"
          />
        </FormField>

        <FormField
          id="nickname"
          v-slot="{ aria, invalid }"
          label="닉네임"
          required
          :error="fieldErrors.nickname"
          :status="nicknameStatus"
          hint="커뮤니티에서 보이는 이름이에요. (2~20자)"
        >
          <input
            v-bind="aria"
            v-model="form.nickname"
            class="input"
            :class="{ invalid }"
            autocomplete="nickname"
            :maxlength="NICKNAME_MAX_LENGTH"
            @blur="onNicknameBlur"
          />
        </FormField>
      </div>

      <div class="form-row">
        <FormField
          id="schoolLevel"
          v-slot="{ aria, invalid }"
          label="학교급"
          required
          :error="fieldErrors.schoolLevel"
        >
          <select
            v-bind="aria"
            v-model="form.schoolLevel"
            class="input"
            :class="{ invalid }"
            @blur="blur('schoolLevel')"
            @change="touch('schoolLevel')"
          >
            <option value="" disabled>선택해 주세요</option>
            <option v-for="level in SCHOOL_LEVELS" :key="level" :value="level">{{ level }}</option>
          </select>
        </FormField>

        <FormField id="grade" v-slot="{ aria }" label="학년" optional>
          <select v-bind="aria" v-model="form.grade" class="input" :disabled="!form.schoolLevel">
            <option value="">
              {{ form.schoolLevel ? '선택해 주세요' : '학교급을 먼저 선택해 주세요' }}
            </option>
            <option v-for="grade in gradeOptions" :key="grade" :value="grade">{{ grade }}</option>
          </select>
        </FormField>
      </div>

      <FormField id="targetLevel" v-slot="{ aria }" label="학습 목표" optional>
        <input
          v-bind="aria"
          v-model="form.targetLevel"
          class="input"
          maxlength="100"
          placeholder="예: 내신 1등급, 미적분 기초 정복"
        />
      </FormField>

      <FormField
        id="dailyGoalCount"
        v-slot="{ aria, invalid }"
        label="하루 목표 문항 수"
        :error="fieldErrors.dailyGoalCount"
        hint="하루에 풀 문제 수예요. 학습 현황에서 목표 달성 여부를 볼 때 쓰이고, 마이페이지에서 언제든 바꿀 수 있어요."
      >
        <input
          v-bind="aria"
          v-model.number="form.dailyGoalCount"
          class="input"
          :class="{ invalid }"
          type="number"
          inputmode="numeric"
          min="1"
          max="100"
          @blur="blur('dailyGoalCount')"
        />
      </FormField>

      <fieldset
        class="terms"
        :aria-describedby="fieldErrors.agreeTerms ? 'terms-error' : undefined"
      >
        <legend class="terms-legend">약관 동의</legend>
        <div class="terms-row">
          <label class="check">
            <input
              id="agreeTerms"
              v-model="form.agreeTerms"
              type="checkbox"
              :aria-invalid="fieldErrors.agreeTerms && !form.agreeTerms ? 'true' : 'false'"
              aria-required="true"
            />
            <span>이용약관에 동의합니다. <span class="required">(필수)</span></span>
          </label>
          <button type="button" class="btn-link" @click="openTerms('terms')">보기</button>
        </div>
        <div class="terms-row">
          <label class="check">
            <input
              id="agreePrivacy"
              v-model="form.agreePrivacy"
              type="checkbox"
              :aria-invalid="fieldErrors.agreeTerms && !form.agreePrivacy ? 'true' : 'false'"
              aria-required="true"
            />
            <span>개인정보 수집 및 이용에 동의합니다. <span class="required">(필수)</span></span>
          </label>
          <button type="button" class="btn-link" @click="openTerms('privacy')">보기</button>
        </div>
        <span v-if="fieldErrors.agreeTerms" id="terms-error" class="field-error" role="alert">
          {{ fieldErrors.agreeTerms }}
        </span>
      </fieldset>

      <p v-if="formError" class="alert alert-error" role="alert">{{ formError }}</p>
      <EmailLoginNotice
        v-if="googleNotice"
        :message="googleNotice.message"
        action-label="이메일로 로그인해서 복구하기"
        @action="loginWithEmail(googleNotice.email)"
      />

      <button class="btn btn-primary btn-block" type="submit" :disabled="loading">
        {{ loading ? '가입 중…' : '회원가입' }}
      </button>
    </form>

    <p class="footer-link">
      이미 계정이 있으신가요?
      <RouterLink :to="loginLink" class="text-link">로그인</RouterLink>
    </p>

    <TermsModal v-model:open="termsModal.open" :type="termsModal.type" />
    <RestoreAccountModal
      v-model:open="googleRestore.open"
      :id-token="googleRestore.idToken"
      @restored="router.replace(redirect ?? '/')"
      @suspended="formError = $event"
    />
  </section>
</template>

<style scoped>
.google-notice {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  margin-bottom: 16px;
}

/* 입력란 오른쪽에 버튼 (인증번호 받기 · 확인) */
.input-action {
  display: flex;
  gap: 8px;
}

.input-action .input {
  flex: 1;
  min-width: 0;
}

.input-action .btn {
  flex-shrink: 0;
  padding: 0 14px;
}

.login-action {
  align-self: flex-start;
  height: 34px;
  padding: 0 14px;
  font-size: 14px;
}

.footer-link {
  margin: 20px 0 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-sub);
}

.terms {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
}

.terms-legend {
  padding: 0 6px;
  font-size: 14px;
  font-weight: 600;
}

.terms-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  font-size: 14px;
}

.terms .required {
  color: var(--color-danger);
}

.terms .field-error {
  font-size: 13px;
  color: var(--color-danger);
}

@media (max-width: 480px) {
  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
