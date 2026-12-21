<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { withdraw } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'
import { getErrorField, getErrorMessage } from '@/utils/error'
import AppModal from '@/components/common/AppModal.vue'
import FormField from '@/components/common/FormField.vue'
import PasswordInput from '@/components/common/PasswordInput.vue'

/**
 * 회원 탈퇴. 확인 모달에서 본인 확인을 거친다.
 * - 이메일 가입 회원: 현재 비밀번호 (서버가 확인 · 틀리면 PASSWORD_MISMATCH)
 * - Google 가입 회원: 비밀번호가 없어 "탈퇴" 를 직접 입력 (Google 재인증은 하지 않는다)
 */
const CONFIRM_WORD = '탈퇴'

const auth = useAuthStore()
const membership = useMembershipStore()
const router = useRouter()

const isGoogleMember = computed(() => auth.member?.provider === 'GOOGLE')

const open = ref(false)
const currentPassword = ref('')
const confirmText = ref('')
const withdrawing = ref(false)
const passwordError = ref('')
const errorMessage = ref('')

const canSubmit = computed(() =>
  isGoogleMember.value ? confirmText.value.trim() === CONFIRM_WORD : currentPassword.value !== '',
)

// 모달을 닫으면 입력값과 오류를 지운다. (비밀번호가 화면에 남지 않게)
watch(open, (isOpen) => {
  if (isOpen) return
  currentPassword.value = ''
  confirmText.value = ''
  passwordError.value = ''
  errorMessage.value = ''
})

watch(currentPassword, () => {
  passwordError.value = ''
})

async function onWithdraw() {
  if (!canSubmit.value || withdrawing.value) return
  passwordError.value = ''
  errorMessage.value = ''
  withdrawing.value = true
  try {
    await withdraw(isGoogleMember.value ? undefined : currentPassword.value)
    open.value = false
    membership.reset()
    auth.clearAuth()
    router.replace({ name: 'home' })
  } catch (error) {
    const message = getErrorMessage(error, '탈퇴하지 못했어요.')
    if (getErrorField(error) === 'currentPassword') passwordError.value = message
    else errorMessage.value = message
  } finally {
    withdrawing.value = false
  }
}
</script>

<template>
  <div class="card danger-zone">
    <div>
      <h2 class="section-title">회원 탈퇴</h2>
      <p class="meta">탈퇴해도 다시 로그인하면 이메일 인증을 거쳐 계정을 복구할 수 있어요.</p>
    </div>
    <button class="btn btn-danger" type="button" @click="open = true">탈퇴하기</button>
  </div>

  <AppModal v-model:open="open" title="정말 탈퇴하시겠어요?">
    <ul class="notice">
      <li>탈퇴하면 바로 로그아웃돼요.</li>
      <li>
        작성한 글과 댓글은 지워지지 않고 작성자가 <strong>"탈퇴한 회원"</strong>으로 표시돼요.
      </li>
      <li>나중에 같은 계정으로 다시 로그인하면 이메일 인증을 거쳐 계정을 복구할 수 있어요.</li>
    </ul>

    <form id="withdraw-form" class="form" novalidate @submit.prevent="onWithdraw">
      <FormField
        v-if="isGoogleMember"
        id="withdrawConfirm"
        v-slot="{ aria }"
        label="확인을 위해 ‘탈퇴’를 입력해 주세요"
        hint="Google 계정으로 가입해 비밀번호가 없어요."
      >
        <input
          v-bind="aria"
          v-model="confirmText"
          class="input"
          type="text"
          autocomplete="off"
          :placeholder="CONFIRM_WORD"
        />
      </FormField>
      <FormField
        v-else
        id="withdrawPassword"
        v-slot="{ aria, invalid }"
        label="본인 확인을 위해 현재 비밀번호를 입력해 주세요"
        :error="passwordError"
      >
        <PasswordInput
          v-bind="aria"
          v-model="currentPassword"
          :invalid="invalid"
          autocomplete="current-password"
          caps-lock-hint
        />
      </FormField>

      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    </form>

    <template #footer>
      <button type="button" class="btn btn-secondary" @click="open = false">취소</button>
      <button
        type="submit"
        form="withdraw-form"
        class="btn btn-danger"
        :disabled="!canSubmit || withdrawing"
      >
        {{ withdrawing ? '처리 중…' : '탈퇴하기' }}
      </button>
    </template>
  </AppModal>
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 4px;
}

.meta {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.danger-zone {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.notice {
  margin: 0 0 20px;
  padding-left: 20px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--color-text-sub);
}

@media (max-width: 600px) {
  .danger-zone {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
