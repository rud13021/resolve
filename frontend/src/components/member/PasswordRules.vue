<script setup>
import { computed } from 'vue'
import { passwordRuleStates } from '@/constants/member'

/** 비밀번호 규칙을 항상 보여 주고, 입력에 따라 충족 여부를 표시한다. */
const props = defineProps({
  id: { type: String, required: true },
  password: { type: String, default: '' },
})

const STATE_TEXT = { idle: '', met: '충족', unmet: '미충족' }
const rules = computed(() => passwordRuleStates(props.password))
</script>

<template>
  <ul :id="id" class="password-rules" aria-label="비밀번호 규칙">
    <li v-for="rule in rules" :key="rule.key" :class="rule.state">
      <span class="mark" aria-hidden="true">{{ rule.state === 'met' ? '✓' : '•' }}</span>
      {{ rule.label }}
      <span v-if="STATE_TEXT[rule.state]" class="sr-only">({{ STATE_TEXT[rule.state] }})</span>
    </li>
  </ul>
</template>

<style scoped>
.password-rules {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: 13px;
  color: var(--color-text-sub);
}

.mark {
  display: inline-block;
  width: 12px;
  text-align: center;
}

.met {
  color: var(--color-success);
}

.unmet {
  color: var(--color-danger);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}
</style>
