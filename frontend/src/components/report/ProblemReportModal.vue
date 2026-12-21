<script setup>
import { computed, ref, watch } from 'vue'
import { reportProblem } from '@/api/report'
import AppModal from '@/components/common/AppModal.vue'
import { PROBLEM_REPORT_REASON_MAX } from '@/constants/report'
import { useToastStore } from '@/stores/toast'
import { getErrorMessage } from '@/utils/error'

/**
 * 문제 오류 신고 모달 (F1325). 문제 · 정답 · 해설에서 틀린 부분을 적는다 (필수, 500자).
 *   <ProblemReportModal v-model:open="open" :problem-id="problemId" />
 */
const props = defineProps({
  problemId: { type: Number, default: null },
})
const open = defineModel('open', { type: Boolean, default: false })

const toast = useToastStore()
const reason = ref('')
const touched = ref(false)
const submitting = ref(false)
const errorMessage = ref('')

watch(open, (value) => {
  if (value) {
    reason.value = ''
    touched.value = false
    errorMessage.value = ''
  }
})

const modalOpen = computed({
  get: () => open.value,
  set: (value) => {
    if (!value && submitting.value) return
    open.value = value
  },
})

const trimmed = computed(() => reason.value.trim())
const reasonError = computed(() => {
  if (!trimmed.value) return '어떤 부분이 틀렸는지 적어 주세요.'
  if (trimmed.value.length > PROBLEM_REPORT_REASON_MAX)
    return `${PROBLEM_REPORT_REASON_MAX}자 이하로 적어 주세요.`
  return ''
})

async function submit() {
  touched.value = true
  if (reasonError.value || submitting.value || props.problemId == null) return
  submitting.value = true
  errorMessage.value = ''
  try {
    await reportProblem(props.problemId, trimmed.value)
    toast.success('오류 신고가 접수되었습니다. 확인 후 고칠게요.')
    submitting.value = false
    open.value = false
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '신고하지 못했습니다. 잠시 후 다시 시도해 주세요.')
    submitting.value = false
  }
}
</script>

<template>
  <AppModal v-model:open="modalOpen" title="문제 오류 신고">
    <form id="problem-report-form" class="report-form" @submit.prevent="submit">
      <label class="field">
        <span class="label">어떤 부분이 틀렸나요?</span>
        <textarea
          v-model="reason"
          class="input"
          :class="{ invalid: touched && reasonError }"
          rows="4"
          :maxlength="PROBLEM_REPORT_REASON_MAX + 50"
          placeholder="예) 정답이 ③ 으로 되어 있는데 계산하면 ④ 가 나와요. / 보기 ② 의 수식이 깨져 보여요."
          :aria-invalid="touched && !!reasonError"
          aria-describedby="problem-report-error"
        />
        <span class="meta">
          <span v-if="touched && reasonError" id="problem-report-error" class="error">
            {{ reasonError }}
          </span>
          <span class="count">{{ trimmed.length }} / {{ PROBLEM_REPORT_REASON_MAX }}</span>
        </span>
      </label>
      <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    </form>
    <template #footer>
      <button
        type="button"
        class="btn btn-secondary"
        :disabled="submitting"
        @click="modalOpen = false"
      >
        취소
      </button>
      <button
        type="submit"
        form="problem-report-form"
        class="btn btn-primary"
        :disabled="submitting"
      >
        {{ submitting ? '접수 중…' : '신고하기' }}
      </button>
    </template>
  </AppModal>
</template>

<style scoped>
.report-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.label {
  font-size: 14px;
  font-weight: 600;
}

.field textarea {
  resize: vertical;
}

.meta {
  display: flex;
  gap: 8px;
  font-size: 12px;
}

.error {
  color: var(--color-danger);
}

.count {
  margin-left: auto;
  color: var(--color-text-muted);
}
</style>
