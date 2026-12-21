<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { checkLoginId } from '@/api/auth'
import { setLoginId } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { getErrorField, getErrorMessage } from '@/utils/error'
import { useAvailabilityCheck } from '@/composables/useAvailabilityCheck'
import { focusField, useFormValidation } from '@/composables/useFormValidation'
import FormField from '@/components/common/FormField.vue'
import { LOGIN_ID_MAX_LENGTH, validateLoginId } from '@/constants/member'

/**
 * 아이디 설정. 아이디 없이 가입한 회원(아이디 도입 전 가입)이 한 번만 정할 수 있다. Google 가입 회원에게는 보여 주지 않는다.
 * (보여 줄지는 부모가 정하지만, 방금 설정했으면 카드를 바로 없애지 않고 완료 메시지를 보여 준다)
 */
const props = defineProps({
  profileReady: { type: Boolean, default: false },
})

const auth = useAuthStore()
const member = computed(() => auth.member)

const loginIdForm = reactive({ loginId: '' })
const loginIdSaving = ref(false)
const loginIdMessage = ref({ type: '', text: '' })
const loginIdJustSet = ref(false)
const isGoogleMember = computed(() => auth.member?.provider === 'GOOGLE')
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
  if (!props.profileReady) return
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
</script>

<template>
  <div v-if="member && showLoginIdCard" class="card">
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
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 16px;
}

.form-lock {
  display: contents;
  margin: 0;
  padding: 0;
  border: 0;
  min-width: 0;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
