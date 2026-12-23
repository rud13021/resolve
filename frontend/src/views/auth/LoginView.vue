<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import {
  getErrorMessage,
  getSuspendedMessage,
  isSuspendedAccountError,
  isWithdrawnMemberError,
  isWithdrawnPasswordAccountError,
} from '@/utils/error'
import { readGoogleEmail } from '@/utils/googleToken'
import { safeRedirect } from '@/utils/redirect'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import {
  passwordResetState,
  readLoginEmail,
  useLoginWithEmail,
} from '@/composables/useLoginWithEmail'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'
import GoogleButton from '@/components/auth/GoogleButton.vue'
import RestoreAccountModal from '@/components/auth/RestoreAccountModal.vue'
import EmailLoginNotice from '@/components/auth/EmailLoginNotice.vue'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ identifier: '', password: '' })
const loading = ref(false)
const errorMessage = ref('')
// 탈퇴한 계정 복구 모달. 이메일 로그인이 403 으로 답하면 방금 입력한 값으로,
// Google 로그인이 withdrawn 으로 답하면 Google ID 토큰으로 연다.
const restoreModal = reactive({ open: false, identifier: '', password: '', idToken: '' })
// Google 로 들어왔는데 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정이 있을 때의 안내: { message, email }
const googleNotice = ref(null)
const { goToLoginWithEmail } = useLoginWithEmail()

// 로그인 전에 가려던 페이지. 앱 안의 경로만 허용한다.
const redirect = computed(() => safeRedirect(route.query.redirect))
const signupLink = computed(() => ({
  name: 'signup',
  query: redirect.value ? { redirect: redirect.value } : {},
}))
// 비밀번호 찾기. 이메일을 입력해 두었으면 찾기 화면에 채우도록 state 로 넘긴다. (쿼리에는 넣지 않는다)
const passwordResetLink = computed(() => {
  const identifier = form.identifier.trim()
  return {
    name: 'password-reset',
    query: redirect.value ? { redirect: redirect.value } : {},
    state: passwordResetState(identifier.includes('@') ? identifier : ''),
  }
})

// 로그인 페이지로 보내진 이유 (라우터 가드 · 401 인터셉터가 reason 쿼리로 알려 준다)
const REASON_MESSAGES = {
  expired: '로그인 시간이 만료됐어요. 다시 로그인해 주세요.',
  required: '로그인이 필요한 페이지예요.',
  // 로그인한 채로 관리자에게 정지됐을 때 (http.js 인터셉터가 로그아웃시키고 보낸다)
  suspended: '이용이 정지된 계정이에요. 문의가 필요하면 관리자에게 연락해 주세요.',
}
const reasonMessage = computed(() => REASON_MESSAGES[route.query.reason] ?? '')

const { errors, blur, validateAll } = useFormValidation(form, {
  identifier: () => (form.identifier.trim() ? '' : '이메일 또는 아이디를 입력해 주세요.'),
  password: () => (form.password ? '' : '비밀번호를 입력해 주세요.'),
})

/** 이메일을 채우고 비밀번호 칸으로 이동한다. (다른 화면이 넘겨 준 이메일 · 탈퇴 계정 안내의 버튼) */
async function fillEmail(email) {
  form.identifier = email
  form.password = ''
  googleNotice.value = null
  errorMessage.value = ''
  await nextTick()
  focusField(email ? 'password' : 'identifier')
}

onMounted(() => {
  const email = readLoginEmail()
  if (email) fillEmail(email)
  else focusField('identifier')
})

function onUseEmailLogin() {
  goToLoginWithEmail(googleNotice.value.email, { redirect: redirect.value, onSamePage: fillEmail })
}

/** Google 계정을 고른 뒤: 가입한 계정이면 로그인, 처음이면 가입 화면에서 추가 정보를 받는다. 탈퇴한 계정이면 복구할지 묻는다. */
async function onGoogleCredential(idToken) {
  errorMessage.value = ''
  googleNotice.value = null
  loading.value = true
  try {
    const result = await auth.loginWithGoogle(idToken)
    if (result === 'new') {
      router.push(signupLink.value)
      return
    }
    if (result === 'withdrawn') {
      Object.assign(restoreModal, { open: true, identifier: '', password: '', idToken })
      return
    }
    router.replace(redirect.value ?? '/')
  } catch (error) {
    // 같은 이메일로 가입했다가 탈퇴한 이메일 · 비밀번호 계정이 있다: 이메일로 로그인해 복구하도록 안내한다.
    if (isWithdrawnPasswordAccountError(error)) {
      googleNotice.value = { message: getErrorMessage(error), email: readGoogleEmail(idToken) }
      return
    }
    errorMessage.value = isSuspendedAccountError(error)
      ? getSuspendedMessage(error)
      : getErrorMessage(error, 'Google 로그인에 실패했어요.')
  } finally {
    loading.value = false
  }
}

async function onSubmit() {
  errorMessage.value = ''
  googleNotice.value = null
  if (!validateAll()) {
    focusField(errors.value.identifier ? 'identifier' : 'password')
    return
  }

  loading.value = true
  try {
    const identifier = form.identifier.trim()
    try {
      await auth.login(identifier, form.password)
    } catch (error) {
      // WITHDRAWN_MEMBER(403) 는 비밀번호는 맞지만 탈퇴한 계정이라는 뜻이다. 복구 모달에서 인증번호를 받아 복구한다.
      // 같은 403 이어도 정지(SUSPENDED_ACCOUNT)는 복구할 수 없으므로 아래에서 정지 안내를 보여 준다.
      if (!isWithdrawnMemberError(error)) throw error
      Object.assign(restoreModal, {
        open: true,
        identifier,
        password: form.password,
        idToken: '',
      })
      return
    }
    router.replace(redirect.value ?? '/')
  } catch (error) {
    if (isSuspendedAccountError(error)) {
      errorMessage.value = getSuspendedMessage(error)
      return
    }
    // 어느 쪽이 틀렸는지는 알려 주지 않으므로 폼 전체 오류로 보여 주고, 다시 입력하기 쉽게 비밀번호로 이동한다.
    errorMessage.value = getErrorMessage(error, '로그인에 실패했어요.')
    focusField('password')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="card auth-card">
    <h1 class="page-title">로그인</h1>
    <p class="page-desc">Re:Solve 에 오신 것을 환영해요.</p>

    <p v-if="route.query.signup === 'done'" class="alert alert-success notice" role="status">
      회원가입이 완료되었어요. 로그인해 주세요.
    </p>
    <p v-else-if="route.query.reset === 'done'" class="alert alert-success notice" role="status">
      비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.
    </p>
    <p v-else-if="reasonMessage" class="alert alert-info notice" role="status">
      {{ reasonMessage }}
    </p>

    <form class="form" novalidate @submit.prevent="onSubmit">
      <FormField
        id="identifier"
        v-slot="{ aria, invalid }"
        label="이메일 또는 아이디"
        :error="errors.identifier"
      >
        <input
          v-bind="aria"
          v-model="form.identifier"
          class="input"
          :class="{ invalid }"
          type="text"
          autocomplete="username"
          autocapitalize="none"
          spellcheck="false"
          autofocus
          placeholder="이메일 또는 아이디"
          @blur="blur('identifier')"
        />
      </FormField>

      <FormField id="password" v-slot="{ aria, invalid }" label="비밀번호" :error="errors.password">
        <PasswordInput
          v-bind="aria"
          v-model="form.password"
          :invalid="invalid"
          autocomplete="current-password"
          placeholder="비밀번호"
          caps-lock-hint
          @blur="blur('password')"
        />
      </FormField>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
      <EmailLoginNotice
        v-if="googleNotice"
        :message="googleNotice.message"
        action-label="이메일로 로그인해서 복구하기"
        @action="onUseEmailLogin"
      />

      <button class="btn btn-primary btn-block" type="submit" :disabled="loading">
        {{ loading ? '로그인 중…' : '로그인' }}
      </button>
      <RouterLink :to="passwordResetLink" class="text-link forgot-link">
        비밀번호를 잊으셨나요?
      </RouterLink>
    </form>

    <GoogleButton
      text="signin_with"
      divider-text="또는"
      divider-position="above"
      @credential="onGoogleCredential"
    />

    <p class="footer-link">
      아직 회원이 아니신가요?
      <RouterLink :to="signupLink" class="text-link">회원가입</RouterLink>
    </p>

    <RestoreAccountModal
      v-model:open="restoreModal.open"
      :identifier="restoreModal.identifier"
      :password="restoreModal.password"
      :id-token="restoreModal.idToken"
      @restored="router.replace(redirect ?? '/')"
      @suspended="errorMessage = $event"
    />
  </section>
</template>

<style scoped>
.notice {
  margin: 0 0 16px;
}

.forgot-link {
  align-self: center;
  font-size: 14px;
}

.footer-link {
  margin: 20px 0 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-sub);
}
</style>
