<script setup>
/** 대시보드 지표 카드: 이름, 큰 숫자, 보조 문구. to 가 있으면 링크로 동작한다. */
defineProps({
  label: { type: String, required: true },
  value: { type: [Number, String], default: null },
  hint: { type: String, default: '' },
  tone: { type: String, default: 'default' }, // default | danger | warn
  loading: { type: Boolean, default: false },
  to: { type: [String, Object], default: null },
})

const format = (value) => (typeof value === 'number' ? value.toLocaleString() : value)
</script>

<template>
  <component
    :is="to ? 'RouterLink' : 'div'"
    :to="to"
    class="stat-card"
    :class="[`tone-${tone}`, { link: to }]"
  >
    <span class="stat-label">{{ label }}</span>
    <span v-if="loading" class="skeleton stat-skeleton" aria-hidden="true" />
    <strong v-else class="stat-value">{{ value === null ? '–' : format(value) }}</strong>
    <span v-if="hint" class="stat-hint">{{ hint }}</span>
  </component>
</template>

<style scoped>
.stat-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  padding: 18px 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
}

.stat-card.link:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-sm);
}

.stat-label {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 600;
}

.stat-value {
  color: var(--color-text);
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.tone-danger .stat-value {
  color: var(--color-danger);
}

.tone-warn .stat-value {
  color: var(--color-warn);
}

.stat-hint {
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.stat-skeleton {
  width: 72px;
  height: 32px;
}
</style>
