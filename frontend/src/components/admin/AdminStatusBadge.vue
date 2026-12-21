<script setup>
/** 관리자 화면의 상태 배지. tone: success | danger | warn | muted | primary */
defineProps({
  label: { type: String, required: true },
  tone: { type: String, default: 'muted' },
})
</script>

<template>
  <span class="status-badge" :class="`tone-${tone}`">{{ label }}</span>
</template>

<style scoped>
.status-badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.tone-success {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.tone-danger {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.tone-warn {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.tone-primary {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tone-muted {
  background: var(--color-surface-subtle);
  color: var(--color-text-muted);
}
</style>
