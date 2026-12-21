<script setup>
import { computed, ref, watch } from 'vue'
import { reportContent } from '@/api/report'
import AppModal from '@/components/common/AppModal.vue'
import { REPORT_DETAIL_MAX, REPORT_REASONS } from '@/constants/report'
import { useToastStore } from '@/stores/toast'
import { getErrorMessage } from '@/utils/error'

/**
 * 게시글 · 댓글 신고 모달 (F1323). 사유를 고르고, 필요하면 자세한 내용(선택, 200자)을 적는다.
 *   <ReportModal v-model:open="open" target-type="COMMENT" :target-id="commentId" />
 * 접수되면 토스트를 띄우고 닫는다. 이미 신고한 대상(409) 등 오류는 모달 안에 보여 준다.
 */
const props = defineProps({
  targetType: { type: String, required: true },
  targetId: { type: Number, default: null },
})
const emit = defineEmits(['reported'])
const open = defineModel('open', { type: Boolean, default: false })

const toast = useToastStore()
const reasonType = ref('')
const detail = ref('')
const submitting = ref(false)
const errorMessage = ref('')

watch(open, (value) => {
  if (value) {
    reasonType.value = ''
    detail.value = ''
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

const targetLabel = computed(() => (props.targetType === 'COMMENT' ? '댓글' : '게시글'))
const detailTooLong = computed(() => detail.value.trim().length > REPORT_DETAIL_MAX)
const canSubmit = computed(() => !!reasonType.value && !detailTooLong.value && !submitting.value)

async function submit() {
  if (!canSubmit.value || props.targetId == null) return
  submitting.value = true
  errorMessage.value = ''
  try {
    const trimmed = detail.value.trim()
    await reportContent({
      targetType: props.targetType,
      targetId: props.targetId,
      reasonType: reasonType.value,
      reasonDetail: trimmed || undefined,
    })
    toast.success('신고가 접수되었습니다. 관리자가 확인할게요.')
    emit('reported')
    submitting.value = false
    open.value = false
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '신고하지 못했습니다. 잠시 후 다시 시도해 주세요.')
    submitting.value = false
  }
}
</script>

<template>
  <AppModal v-model:open="modalOpen" :title="`${targetLabel} 신고`">
    <form id="report-form" class="report-form" @submit.prevent="submit">
      <fieldset class="reasons">
        <legend class="label">신고 사유</legend>
        <label v-for="reason in REPORT_REASONS" :key="reason.value" class="reason">
          <input v-model="reasonType" type="radio" name="report-reason" :value="reason.value" />
          <span>{{ reason.label }}</span>
        </label>
      </fieldset>

      <label class="detail">
        <span class="label">자세한 내용 <span class="optional">(선택)</span></span>
        <textarea
          v-model="detail"
          class="input"
          rows="3"
          :maxlength="REPORT_DETAIL_MAX + 50"
          placeholder="관리자가 확인할 때 참고할 내용을 적어 주세요."
          :aria-invalid="detailTooLong"
        />
        <span class="count" :class="{ over: detailTooLong }">
          {{ detail.trim().length }} / {{ REPORT_DETAIL_MAX }}
        </span>
      </label>

      <p class="notice">허위 신고가 반복되면 이용이 제한될 수 있어요.</p>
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
      <button type="submit" form="report-form" class="btn btn-danger" :disabled="!canSubmit">
        {{ submitting ? '접수 중…' : '신고하기' }}
      </button>
    </template>
  </AppModal>
</template>

<style scoped>
.report-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.reasons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin: 0;
  padding: 0;
  border: none;
}

.reasons .label {
  width: 100%;
  margin-bottom: 4px;
}

.label {
  font-size: 14px;
  font-weight: 600;
}

.optional {
  color: var(--color-text-muted);
  font-weight: 400;
}

.reason {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  cursor: pointer;
}

.detail {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.detail textarea {
  resize: vertical;
}

.count {
  align-self: flex-end;
  color: var(--color-text-muted);
  font-size: 12px;
}

.count.over {
  color: var(--color-danger);
}

.notice {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 13px;
}
</style>
