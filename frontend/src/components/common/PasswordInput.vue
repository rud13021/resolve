<script setup>
import { ref } from 'vue'

/**
 * 비밀번호 입력란 + 보기/숨기기 버튼.
 * id · aria-* · autocomplete · placeholder 등 나머지 속성은 input 에 그대로 전달된다.
 * capsLockHint 를 켜면 Caps Lock 이 켜져 있을 때 안내를 보여 준다.
 */
defineOptions({ inheritAttrs: false })

defineProps({
  invalid: { type: Boolean, default: false },
  capsLockHint: { type: Boolean, default: false },
})
const model = defineModel({ type: String, default: '' })
const emit = defineEmits(['blur'])

const visible = ref(false)
const capsLockOn = ref(false)
const input = ref(null)

function onKey(event) {
  // 자동 완성 등으로 발생한 이벤트에는 getModifierState 가 없을 수 있다.
  capsLockOn.value = event.getModifierState?.('CapsLock') ?? false
}

function onBlur(event) {
  capsLockOn.value = false
  emit('blur', event)
}

defineExpose({ focus: () => input.value?.focus() })
</script>

<template>
  <div class="password-input">
    <input
      v-bind="$attrs"
      ref="input"
      v-model="model"
      class="input"
      :class="{ invalid }"
      :type="visible ? 'text' : 'password'"
      @keydown="onKey"
      @keyup="onKey"
      @blur="onBlur"
    />
    <button
      type="button"
      class="toggle"
      :aria-pressed="visible"
      :aria-label="visible ? '비밀번호 숨기기' : '비밀번호 보기'"
      @click="visible = !visible"
    >
      {{ visible ? '숨기기' : '보기' }}
    </button>
  </div>
  <span v-if="capsLockHint && capsLockOn" class="caps-lock" role="status">
    Caps Lock이 켜져 있어요.
  </span>
</template>

<style scoped>
.password-input {
  position: relative;
}

.password-input .input {
  padding-right: 64px;
}

.toggle {
  position: absolute;
  top: 1px;
  right: 1px;
  bottom: 1px;
  width: 58px;
  border: none;
  border-radius: 0 var(--radius) var(--radius) 0;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.toggle:hover,
.toggle:focus-visible {
  color: var(--color-primary);
}

.caps-lock {
  font-size: 13px;
  color: #e8590c;
}
</style>
