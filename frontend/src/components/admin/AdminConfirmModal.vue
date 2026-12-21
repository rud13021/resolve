<script setup>
import { computed, ref, watch } from 'vue'
import AppModal from '@/components/common/AppModal.vue'

/**
 * 위험한 관리자 동작 확인. reasonRequired 면 사유(1~reasonMax자)를 입력해야 확인 버튼이 눌린다.
 *   <AdminConfirmModal v-model:open="open" title="회원 정지" confirm-label="정지" danger reason-required
 *     :busy="busy" @confirm="(reason) => …">본문</AdminConfirmModal>
 * reasonOptional 이면 사유 칸을 보여 주되 비워도 된다. (비우면 undefined 를 보낸다)
 * 처리 중(busy)에는 닫히지 않는다. 열릴 때마다 사유를 비운다.
 */
const props = defineProps({
  title: { type: String, required: true },
  confirmLabel: { type: String, default: '확인' },
  danger: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  reasonRequired: { type: Boolean, default: false },
  reasonOptional: { type: Boolean, default: false },
  reasonLabel: { type: String, default: '사유' },
  reasonPlaceholder: { type: String, default: '' },
  reasonMax: { type: Number, default: 200 },
})
const emit = defineEmits(['confirm'])
const open = defineModel('open', { type: Boolean, default: false })

const reason = ref('')
const touched = ref(false)

watch(open, (value) => {
  if (value) {
    reason.value = ''
    touched.value = false
  }
})

const modalOpen = computed({
  get: () => open.value,
  set: (value) => {
    if (!value && props.busy) return
    open.value = value
  },
})

const trimmed = computed(() => reason.value.trim())
const showReason = computed(() => props.reasonRequired || props.reasonOptional)
const reasonError = computed(() => {
  if (!showReason.value) return ''
  if (!trimmed.value) return props.reasonRequired ? `${props.reasonLabel}를 입력해 주세요.` : ''
  if (trimmed.value.length > props.reasonMax)
    return `${props.reasonLabel}는 ${props.reasonMax}자 이하로 입력해 주세요.`
  return ''
})

function confirm() {
  touched.value = true
  if (reasonError.value || props.busy) return
  emit('confirm', showReason.value && trimmed.value ? trimmed.value : undefined)
}
</script>

<template>
  <AppModal v-model:open="modalOpen" :title="title">
    <div class="confirm-body">
      <slot />
      <div v-if="showReason" class="field">
        <label for="admin-confirm-reason"
          >{{ reasonLabel }}<span v-if="reasonRequired" class="required">*</span></label
        >
        <textarea
          id="admin-confirm-reason"
          v-model="reason"
          class="input reason"
          :class="{ invalid: touched && reasonError }"
          rows="3"
          :maxlength="reasonMax"
          :placeholder="reasonPlaceholder"
          :disabled="busy"
          @blur="touched = true"
        />
        <div class="reason-meta">
          <span v-if="touched && reasonError" class="field-error">{{ reasonError }}</span>
          <span class="count">{{ trimmed.length }}/{{ reasonMax }}</span>
        </div>
      </div>
    </div>
    <template #footer>
      <button type="button" class="btn btn-secondary" :disabled="busy" @click="modalOpen = false">
        취소
      </button>
      <button
        type="button"
        class="btn"
        :class="danger ? 'btn-danger' : 'btn-primary'"
        :disabled="busy || (showReason && touched && !!reasonError)"
        @click="confirm"
      >
        {{ busy ? '처리 중…' : confirmLabel }}
      </button>
    </template>
  </AppModal>
</template>

<style scoped>
.confirm-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.reason {
  resize: vertical;
  min-height: 84px;
}

.reason-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 4px;
  font-size: 12.5px;
}

.count {
  margin-left: auto;
  color: var(--color-text-muted);
}
</style>
