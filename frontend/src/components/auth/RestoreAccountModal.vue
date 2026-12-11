<script setup>
import { nextTick, ref, watch } from 'vue'
import { sendGoogleRestoreCode, sendRestoreCode } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'
import {
  getErrorField,
  getErrorMessage,
  getSuspendedMessage,
  isSuspendedAccountError,
} from '@/utils/error'
import { useCountdown } from '@/composables/useCountdown'
import { focusField } from '@/composables/useFormValidation'
import { EMAIL_CODE_LENGTH, validateEmailCode } from '@/constants/member'
import AppModal from '@/components/common/AppModal.vue'
import FormField from '@/components/common/FormField.vue'

/**
 * 탈퇴한 계정 복구.
 * 1) 복구할지 묻고 → 2) 가입한 이메일로 인증번호를 보내 → 3) 번호를 확인하면 복구하고 로그인한다.
 * - 이메일 · 비밀번호 계정 (로그인이 403 으로 답했을 때): identifier · password 에 방금 로그인에 쓴 값
 * - Google 계정 (Google 로그인이 withdrawn 으로 답했을 때): idToken 에 Google 버튼이 돌려준 값
 * 서버가 복구 단계마다 이 값으로 본인을 다시 확인한다.
 */
const props = defineProps({
  identifier: { type: String, default: '' },
  password: { type: String, default: '' },
  idToken: { type: String, default: '' },
})
// suspended: 정지된 계정이라 복구할 수 없을 때 (모달을 닫고, 연 화면이 안내 문구를 보여 준다)
const emit = defineEmits(['restored', 'suspended'])
const open = defineModel('open', { type: Boolean, default: false })

const auth = useAuthStore()
const step = ref('confirm') // 'confirm' | 'code'
const maskedEmail = ref('')
const code = ref('')
const codeError = ref('')
const errorMessage = ref('')
const sending = ref(false)
const restoring = ref(false)
const resendTimer = useCountdown()

// 열 때마다 처음 단계부터 시작한다.
watch(open, (isOpen) => {
  if (!isOpen) return
  step.value = 'confirm'
  maskedEmail.value = ''
  code.value = ''
  codeError.value = ''
  errorMessage.value = ''
  resendTimer.stop()
})
watch(code, () => {
  codeError.value = ''
})

/** 관리자가 정지한 계정은 복구할 수 없으므로 모달을 닫고 정지 안내를 넘긴다. */
function closeIfSuspended(error) {
  if (!isSuspendedAccountError(error)) return false
  open.value = false
  emit('suspended', getSuspendedMessage(error))
  return true
}

async function sendCode() {
  errorMessage.value = ''
  codeError.value = ''
  sending.value = true
  try {
    const { data } = props.idToken
      ? await sendGoogleRestoreCode(props.idToken)
      : await sendRestoreCode(props.identifier, props.password)
    maskedEmail.value = data.email
    code.value = ''
    step.value = 'code'
    resendTimer.start(data.resendIn)
    await nextTick()
    focusField('restoreCode')
  } catch (error) {
    if (closeIfSuspended(error)) return
    errorMessage.value = getErrorMessage(error, '인증번호를 보내지 못했어요.')
  } finally {
    sending.value = false
  }
}

async function restore() {
  errorMessage.value = ''
  codeError.value = validateEmailCode(code.value)
  if (codeError.value) {
    focusField('restoreCode')
    return
  }
  restoring.value = true
  try {
    if (props.idToken) await auth.restoreWithGoogle(props.idToken, code.value)
    else await auth.restore(props.identifier, props.password, code.value)
    open.value = false
    emit('restored')
  } catch (error) {
    if (closeIfSuspended(error)) return
    const message = getErrorMessage(error, '계정을 복구하지 못했어요.')
    if (getErrorField(error) === 'code') {
      codeError.value = message
      focusField('restoreCode')
    } else {
      errorMessage.value = message
    }
  } finally {
    restoring.value = false
  }
}
</script>

<template>
  <AppModal v-model:open="open" title="계정 복구">
    <template v-if="step === 'confirm'">
      <p class="lead">탈퇴한 계정이에요. 계정을 복구할까요?</p>
      <p class="desc">
        복구하면 이전 학습 기록과 작성한 글 · 댓글이 다시 연결돼요. 본인 확인을 위해 가입한 이메일로
        인증번호를 보내 드려요.
      </p>
    </template>

    <form v-else id="restore-form" class="form" novalidate @submit.prevent="restore">
      <p class="desc">
        <strong>{{ maskedEmail }}</strong> 로 인증번호를 보냈어요. 5분 안에 입력해 주세요.
      </p>
      <FormField id="restoreCode" v-slot="{ aria, invalid }" label="인증번호" :error="codeError">
        <input
          v-bind="aria"
          v-model.trim="code"
          class="input"
          :class="{ invalid }"
          type="text"
          inputmode="numeric"
          autocomplete="one-time-code"
          :maxlength="EMAIL_CODE_LENGTH"
          placeholder="6자리 숫자"
        />
      </FormField>
      <button
        type="button"
        class="btn-link resend"
        :disabled="sending || resendTimer.remaining.value > 0"
        @click="sendCode"
      >
        {{
          resendTimer.remaining.value > 0
            ? `인증번호 다시 받기 (${resendTimer.remaining.value}초)`
            : '인증번호 다시 받기'
        }}
      </button>
    </form>

    <p v-if="errorMessage" class="alert alert-error error" role="alert">{{ errorMessage }}</p>

    <template #footer>
      <button type="button" class="btn btn-secondary" @click="open = false">취소</button>
      <button
        v-if="step === 'confirm'"
        type="button"
        class="btn btn-primary"
        :disabled="sending"
        @click="sendCode"
      >
        {{ sending ? '보내는 중…' : '인증번호 받기' }}
      </button>
      <button
        v-else
        type="submit"
        form="restore-form"
        class="btn btn-primary"
        :disabled="restoring"
      >
        {{ restoring ? '복구 중…' : '복구하고 로그인' }}
      </button>
    </template>
  </AppModal>
</template>

<style scoped>
.lead {
  margin: 0 0 8px;
  font-weight: 600;
}

.desc {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.resend {
  align-self: flex-start;
  font-size: 14px;
}

.resend:disabled {
  color: var(--color-text-sub);
  text-decoration: none;
  cursor: not-allowed;
}

.error {
  margin: 12px 0 0;
}
</style>
