<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { resetPassword, sendPasswordResetCode, verifyPasswordResetCode } from '@/api/auth'
import { getErrorField, getErrorMessage } from '@/utils/error'
import { safeRedirect } from '@/utils/redirect'
import { useCountdown } from '@/composables/useCountdown'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import { readPasswordResetEmail, useLoginWithEmail } from '@/composables/useLoginWithEmail'
import {
  EMAIL_CODE_LENGTH,
  EMAIL_MAX_LENGTH,
  validateEmail,
  validateEmailCode,
  validateNewPassword,
} from '@/constants/member'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'
import PasswordRules from '@/components/member/PasswordRules.vue'

/**
 * 비밀번호 찾기: 1) 가입한 이메일로 인증번호 받기 → 2) 번호 확인 → 3) 새 비밀번호 설정.
 * 서버는 3단계에서 2단계에 확인한 번호를 다시 대조하므로(이메일만으로는 바꿀 수 없게) 확인한 번호를 메모리에 들고 있다가 함께 보낸다.
 * 바꾸면 이메일을 채운 로그인 화면으로 보낸다.
 */
const route = useRoute()
const { goToLoginWithEmail } = useLoginWithEmail()

const step = ref('email') // 'email' | 'code' | 'password'
const form = reactive({ email: '', code: '', newPassword: '', newPasswordConfirm: '' })
// 인증번호를 보낸 주소 · 2단계에서 확인한 번호 (3단계 요청에 같이 보낸다)
const sentTo = ref('')
const verifiedCode = ref('')
const sending = ref(false)
const verifying = ref(false)
const resetting = ref(false)
// 특정 입력란의 오류가 아닌 것 (1분 제한 · 메일 오류 · 네트워크 등)
const errorMessage = ref('')
const resendTimer = useCountdown()

const redirect = computed(() => safeRedirect(route.query.redirect))
const loginLink = computed(() => ({
  name: 'login',
  query: redirect.value ? { redirect: redirect.value } : {},
}))

const STEP_DESCRIPTIONS = {
  email: '가입한 이메일로 인증번호를 보내 드려요.',
  code: '메일로 받은 인증번호를 입력해 주세요.',
  password: '새로 사용할 비밀번호를 입력해 주세요.',
}

// 단계마다 따로 검증한다. (validateAll 이 화면에 없는 칸까지 검사하지 않도록)
const emailValidation = useFormValidation(form, { email: () => validateEmail(form.email) })
const codeValidation = useFormValidation(form, { code: () => validateEmailCode(form.code) })
const passwordValidation = useFormValidation(form, {
  newPassword: () => validateNewPassword(form.newPassword),
  newPasswordConfirm: () => {
    if (!form.newPasswordConfirm) return '새 비밀번호를 한 번 더 입력해 주세요.'
    return form.newPassword === form.newPasswordConfirm ? '' : '새 비밀번호가 일치하지 않습니다.'
  },
})

// 확인란은 입력하는 동안 일치 여부를 바로 보여 준다. (마이페이지 비밀번호 변경과 같은 방식)
const passwordsDiffer = computed(
  () => !!form.newPasswordConfirm && form.newPassword !== form.newPasswordConfirm,
)
const passwordErrors = computed(() => ({
  ...passwordValidation.errors.value,
  newPasswordConfirm: passwordsDiffer.value
    ? '새 비밀번호가 일치하지 않습니다.'
    : passwordValidation.errors.value.newPasswordConfirm,
}))
const confirmStatus = computed(() =>
  form.newPasswordConfirm && !passwordsDiffer.value
    ? { type: 'success', text: '비밀번호가 일치해요.' }
    : null,
)
const PASSWORD_FIELD_ORDER = ['newPassword', 'newPasswordConfirm']

onMounted(() => {
  // 로그인 칸에 입력해 둔 이메일이 있으면 채운다.
  form.email = readPasswordResetEmail()
  focusField('email')
})

/** 인증번호 받기 (1단계) · 다시 받기 (2단계). 다시 받을 때는 처음 보낸 주소로 보낸다. */
async function sendCode() {
  errorMessage.value = ''
  const resending = step.value === 'code'
  if (!resending && !emailValidation.validateAll()) {
    focusField('email')
    return
  }
  const email = resending ? sentTo.value : form.email.trim()
  sending.value = true
  try {
    const { data } = await sendPasswordResetCode(email)
    sentTo.value = email
    form.code = ''
    codeValidation.reset()
    resendTimer.start(data.resendIn)
    step.value = 'code'
    await nextTick()
    focusField('code')
  } catch (error) {
    // 가입하지 않은 이메일 · Google 가입 계정(field=email)은 이메일 칸 아래에, 그 밖(1분 제한 · 메일 오류)은 폼 오류로 보여 준다.
    const message = getErrorMessage(error, '인증번호를 보내지 못했어요.')
    if (!resending && getErrorField(error) === 'email') {
      emailValidation.setServerError('email', message)
      focusField('email')
    } else {
      errorMessage.value = message
    }
  } finally {
    sending.value = false
  }
}

async function verifyCode() {
  errorMessage.value = ''
  if (!codeValidation.validateAll()) {
    focusField('code')
    return
  }
  verifying.value = true
  try {
    await verifyPasswordResetCode(sentTo.value, form.code)
    verifiedCode.value = form.code
    resendTimer.stop()
    step.value = 'password'
    await nextTick()
    focusField('newPassword')
  } catch (error) {
    const message = getErrorMessage(error, '인증번호를 확인하지 못했어요.')
    if (getErrorField(error) === 'code') {
      codeValidation.setServerError('code', message)
      focusField('code')
    } else {
      errorMessage.value = message
    }
  } finally {
    verifying.value = false
  }
}

/** 이메일 입력 단계로 돌아간다. 입력한 이메일은 그대로 두고 인증 정보는 지운다. */
async function backToEmail(message = '') {
  step.value = 'email'
  sentTo.value = ''
  verifiedCode.value = ''
  Object.assign(form, { code: '', newPassword: '', newPasswordConfirm: '' })
  codeValidation.reset()
  passwordValidation.reset()
  resendTimer.stop()
  errorMessage.value = message
  await nextTick()
  focusField('email')
}

async function submitPassword() {
  errorMessage.value = ''
  passwordValidation.validateAll()
  const firstError = PASSWORD_FIELD_ORDER.find((name) => passwordErrors.value[name])
  if (firstError) {
    focusField(firstError)
    return
  }

  resetting.value = true
  try {
    await resetPassword(sentTo.value, verifiedCode.value, form.newPassword)
    goToLoginWithEmail(sentTo.value, { redirect: redirect.value, query: { reset: 'done' } })
  } catch (error) {
    const field = getErrorField(error)
    // 인증 후 10분이 지났거나 이미 쓴 인증이면(EMAIL_NOT_VERIFIED, field=code) 처음부터 다시 받는다.
    if (field === 'code') {
      backToEmail('인증 시간이 지났어요. 인증번호를 다시 받아 주세요.')
      return
    }
    const message = getErrorMessage(error, '비밀번호를 바꾸지 못했어요.')
    if (field && passwordValidation.setServerError(field, message)) {
      focusField(field)
    } else {
      errorMessage.value = message
    }
  } finally {
    resetting.value = false
  }
}
</script>

<template>
  <section class="card auth-card">
    <h1 class="page-title">비밀번호 찾기</h1>
    <p class="page-desc">{{ STEP_DESCRIPTIONS[step] }}</p>

    <form v-if="step === 'email'" class="form" novalidate @submit.prevent="sendCode">
      <FormField
        id="email"
        v-slot="{ aria, invalid }"
        label="이메일"
        :error="emailValidation.errors.value.email"
      >
        <input
          v-bind="aria"
          v-model="form.email"
          class="input"
          :class="{ invalid }"
          type="email"
          autocomplete="email"
          autocapitalize="none"
          spellcheck="false"
          :maxlength="EMAIL_MAX_LENGTH"
          placeholder="가입한 이메일"
          @blur="emailValidation.blur('email')"
        />
      </FormField>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <button class="btn btn-primary btn-block" type="submit" :disabled="sending">
        {{ sending ? '보내는 중…' : '인증번호 받기' }}
      </button>
    </form>

    <form v-else-if="step === 'code'" class="form" novalidate @submit.prevent="verifyCode">
      <p class="desc">
        <strong>{{ sentTo }}</strong> 로 인증번호를 보냈어요. 5분 안에 입력해 주세요.
      </p>
      <FormField
        id="code"
        v-slot="{ aria, invalid }"
        label="인증번호"
        :error="codeValidation.errors.value.code"
      >
        <input
          v-bind="aria"
          v-model.trim="form.code"
          class="input"
          :class="{ invalid }"
          type="text"
          inputmode="numeric"
          autocomplete="one-time-code"
          :maxlength="EMAIL_CODE_LENGTH"
          placeholder="6자리 숫자"
          @blur="codeValidation.blur('code')"
        />
      </FormField>
      <div class="code-actions">
        <button
          type="button"
          class="btn-link"
          :disabled="sending || resendTimer.remaining.value > 0"
          @click="sendCode"
        >
          {{
            resendTimer.remaining.value > 0
              ? `인증번호 다시 받기 (${resendTimer.remaining.value}초)`
              : '인증번호 다시 받기'
          }}
        </button>
        <button type="button" class="btn-link" @click="backToEmail()">이메일 다시 입력</button>
      </div>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <button class="btn btn-primary btn-block" type="submit" :disabled="verifying">
        {{ verifying ? '확인 중…' : '확인' }}
      </button>
    </form>

    <form v-else class="form" novalidate @submit.prevent="submitPassword">
      <!-- 비밀번호 관리자가 어느 계정의 비밀번호인지 알 수 있도록 이메일을 숨겨 둔다. -->
      <input
        type="email"
        class="sr-only"
        :value="sentTo"
        autocomplete="username"
        readonly
        tabindex="-1"
        aria-hidden="true"
      />
      <FormField
        id="newPassword"
        label="새 비밀번호"
        :error="passwordErrors.newPassword"
        described-by="newPassword-rules"
      >
        <template #default="{ aria, invalid }">
          <PasswordInput
            v-bind="aria"
            v-model="form.newPassword"
            :invalid="invalid"
            autocomplete="new-password"
            caps-lock-hint
            @blur="passwordValidation.blur('newPassword')"
          />
        </template>
        <template #below>
          <PasswordRules id="newPassword-rules" :password="form.newPassword" />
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
          v-model="form.newPasswordConfirm"
          :invalid="invalid"
          autocomplete="new-password"
          @blur="passwordValidation.blur('newPasswordConfirm')"
        />
      </FormField>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <button class="btn btn-primary btn-block" type="submit" :disabled="resetting">
        {{ resetting ? '변경 중…' : '비밀번호 변경' }}
      </button>
    </form>

    <p class="footer-link">
      <RouterLink :to="loginLink" class="text-link">로그인으로 돌아가기</RouterLink>
    </p>
  </section>
</template>

<style scoped>
.desc {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
  overflow-wrap: anywhere;
}

.code-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px 16px;
  font-size: 14px;
}

.code-actions .btn-link:disabled {
  color: var(--color-text-sub);
  text-decoration: none;
  cursor: not-allowed;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

.footer-link {
  margin: 20px 0 0;
  text-align: center;
  font-size: 14px;
  color: var(--color-text-sub);
}
</style>
