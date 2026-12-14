<script setup>
import { computed } from 'vue'
import { percentText } from '@/utils/challenge'

/** 진행 막대 + "n / 목표 (x%)". completed 면 초록색 */
const props = defineProps({
  current: { type: Number, default: 0 },
  target: { type: Number, required: true },
  rate: { type: Number, default: 0 },
  completed: { type: Boolean, default: false },
  /** 막대 위에 붙일 이름 (예: "내 진행") */
  label: { type: String, default: '' },
  compact: { type: Boolean, default: false },
})

const width = computed(() => `${Math.min(100, Math.max(0, Number(props.rate) || 0))}%`)
</script>

<template>
  <div class="progress" :class="{ compact }">
    <div class="progress-text">
      <span v-if="label" class="progress-label">{{ label }}</span>
      <span class="progress-count">
        <strong>{{ current }}</strong> / {{ target }}
        <span class="progress-rate">({{ percentText(rate) }})</span>
      </span>
    </div>
    <div
      class="track"
      role="progressbar"
      :aria-valuenow="current"
      aria-valuemin="0"
      :aria-valuemax="target"
      :aria-label="label || '진행도'"
    >
      <div class="fill" :class="{ done: completed }" :style="{ width }" />
    </div>
  </div>
</template>

<style scoped>
.progress {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.progress-text {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.progress-label {
  font-weight: 600;
}

.progress-count strong {
  font-size: 15px;
  color: var(--color-text);
}

.progress-rate {
  margin-left: 2px;
}

.track {
  height: 8px;
  overflow: hidden;
  background: var(--color-surface-subtle);
  border-radius: 999px;
}

.compact .track {
  height: 6px;
}

.fill {
  height: 100%;
  background: var(--color-primary);
  border-radius: inherit;
  transition: width 0.3s ease;
}

.fill.done {
  background: var(--color-success);
}
</style>
