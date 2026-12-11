<script setup>
import { computed } from 'vue'

/**
 * 라벨 + 입력란 + 안내/오류 메시지를 한 묶음으로 그린다.
 * 기본 슬롯에 넘겨주는 aria 를 입력 요소에 v-bind 하면 id · aria-invalid · aria-describedby 가 붙는다.
 *   <FormField id="email" label="이메일" :error="errors.email" v-slot="{ aria }">
 *     <input v-bind="aria" v-model="form.email" class="input" :class="{ invalid: errors.email }" />
 *   </FormField>
 */
const props = defineProps({
  id: { type: String, required: true },
  label: { type: String, default: '' },
  required: { type: Boolean, default: false },
  /** 비워 둘 수 있는 항목이면 라벨 옆에 "(선택)" 을 붙인다. */
  optional: { type: Boolean, default: false },
  /** 오류 메시지 (있으면 입력란 바로 아래에 표시) */
  error: { type: String, default: '' },
  /** 항상 보여 주는 안내 문구 */
  hint: { type: String, default: '' },
  /** 오류가 없을 때 보여 주는 상태 문구: { type: 'success' | 'info', text } */
  status: { type: Object, default: null },
  /** 입력란을 설명하는 다른 요소의 id (예: 비밀번호 규칙 목록) */
  describedBy: { type: String, default: '' },
})

const errorId = computed(() => `${props.id}-error`)
const statusId = computed(() => `${props.id}-status`)
const hintId = computed(() => `${props.id}-hint`)
const showStatus = computed(() => !props.error && !!props.status?.text)

const aria = computed(() => {
  const describedBy = [
    props.error ? errorId.value : '',
    showStatus.value ? statusId.value : '',
    props.hint ? hintId.value : '',
    props.describedBy,
  ]
    .filter(Boolean)
    .join(' ')
  return {
    id: props.id,
    'aria-invalid': props.error ? 'true' : 'false',
    'aria-describedby': describedBy || undefined,
    'aria-required': props.required ? 'true' : undefined,
  }
})
</script>

<template>
  <div class="field">
    <label v-if="label" :for="id">
      {{ label }}<span v-if="required" class="required" aria-hidden="true">*</span
      ><span v-if="optional" class="optional">(선택)</span>
    </label>
    <slot :aria="aria" :invalid="!!error" />
    <slot name="below" />
    <span v-if="error" :id="errorId" class="field-error" role="alert">{{ error }}</span>
    <span
      v-else-if="showStatus"
      :id="statusId"
      class="field-status"
      :class="status.type"
      role="status"
    >
      {{ status.text }}
    </span>
    <span v-if="hint" :id="hintId" class="hint">{{ hint }}</span>
    <!-- 메시지 아래에 붙는 동작 (예: "로그인하기" 버튼) -->
    <slot name="after" />
  </div>
</template>
