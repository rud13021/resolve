<script setup>
import { computed, reactive, ref } from 'vue'
import { updateMe } from '@/api/member'
import { getErrorField, getErrorMessage } from '@/utils/error'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'
import PasswordRules from '@/components/member/PasswordRules.vue'
import { validateNewPassword } from '@/constants/member'

/** 비밀번호 변경 (이메일 · 비밀번호 가입 회원만). 서버가 현재 비밀번호를 직접 확인하므로 폼을 잠그지 않는다. */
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
</script>

<template>
  <div class="card">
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
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
