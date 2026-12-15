<script setup>
import { computed } from 'vue'
import { nextTier, tierOf } from '@/utils/challenge'
import { formatDate } from '@/utils/date'

/**
 * 등급 사다리 (§14-3): 브론즈 ─ 실버 ─ 골드 ─ 마스터. 목표가 작아 기준값이 겹치는 단계는 서버가 빼서 보낸다.
 * thresholds: [{ tier, count }], history: [{ tier, reachedAt }] (reachedAt null = 이전 기록)
 */
const props = defineProps({
  thresholds: { type: Array, default: () => [] },
  current: { type: Number, default: 0 },
  history: { type: Array, default: () => [] },
  unit: { type: String, default: '개' },
})

const reachedAt = computed(() => new Map(props.history.map((h) => [h.tier, h.reachedAt])))

const steps = computed(() =>
  props.thresholds.map((t) => ({
    ...tierOf(t.tier),
    count: t.count,
    reached: props.current >= t.count,
    reachedAt: reachedAt.value.get(t.tier) ?? null,
  })),
)

const next = computed(() => nextTier(props.thresholds, props.current))
</script>

<template>
  <div class="tier-ladder">
    <ol class="steps">
      <li v-for="step in steps" :key="step.key" class="step" :class="{ reached: step.reached }">
        <span class="icon" aria-hidden="true">{{ step.icon }}</span>
        <span class="label">{{ step.label }}</span>
        <span class="count">{{ step.count }}{{ unit }}</span>
        <span v-if="step.reached && step.reachedAt" class="when">{{
          formatDate(step.reachedAt)
        }}</span>
      </li>
    </ol>
    <p class="next">
      <template v-if="next">
        {{ next.icon }} {{ next.label }}까지
        <strong>{{ next.remaining }}{{ unit }}</strong> 남았어요
      </template>
      <template v-else>모든 등급에 닿았어요 👑</template>
    </p>
  </div>
</template>

<style scoped>
.tier-ladder {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.steps {
  display: flex;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.step {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  min-width: 0;
  padding: 8px 4px;
  color: var(--color-text-muted);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.step .icon {
  font-size: 20px;
  filter: grayscale(1);
  opacity: 0.5;
}

.step.reached {
  color: var(--color-text);
  background: var(--color-primary-soft);
  border-color: var(--color-primary-border);
}

.step.reached .icon {
  filter: none;
  opacity: 1;
}

.label {
  font-size: 12px;
  font-weight: 700;
}

.count {
  font-size: 12px;
}

.when {
  font-size: 11px;
  color: var(--color-text-sub);
}

.next {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.next strong {
  color: var(--color-primary);
}
</style>
