<script setup>
import { computed } from 'vue'
import { tierOf } from '@/utils/challenge'

/** 챌린지 등급 배지 (§14-3). 등급이 없으면 아무것도 그리지 않는다. compact 면 아이콘만 (이름은 title) */
const props = defineProps({
  tier: { type: String, default: null },
  compact: { type: Boolean, default: false },
})
const meta = computed(() => tierOf(props.tier))
</script>

<template>
  <span
    v-if="meta"
    class="tier-badge"
    :class="[`tier-${meta.key.toLowerCase()}`, { compact }]"
    :title="`${meta.label} 등급`"
  >
    <span aria-hidden="true">{{ meta.icon }}</span>
    <span :class="{ 'sr-only': compact }">{{ meta.label }}</span>
  </span>
</template>

<style scoped>
.tier-badge {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 9px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  border-radius: 999px;
}

.tier-badge.compact {
  padding: 0 4px;
  background: transparent;
}

.tier-bronze {
  color: #92400e;
  background: #fdf0e6;
}

.tier-silver {
  color: #475569;
  background: #eef2f6;
}

.tier-gold {
  color: #a16207;
  background: var(--color-warn-bg);
}

.tier-master {
  color: var(--color-ai);
  background: var(--color-ai-soft);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>
