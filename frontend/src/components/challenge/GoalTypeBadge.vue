<script setup>
import { computed } from 'vue'
import { goalTypeOf } from '@/utils/challenge'

/** 챌린지 목표 유형 배지 (아이콘 + 이름) */
const props = defineProps({ goalType: { type: String, default: 'SOLVE_COUNT' } })
const type = computed(() => goalTypeOf(props.goalType))
</script>

<template>
  <span class="goal-badge" :class="`goal-${type.value.toLowerCase()}`">
    <span aria-hidden="true">{{ type.icon }}</span>
    {{ type.label }}
  </span>
</template>

<style scoped>
.goal-badge {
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

.goal-solve_count {
  color: #1d39c4;
  background: var(--color-primary-soft);
}

.goal-correct_count {
  color: #047857;
  background: var(--color-success-bg);
}

.goal-study_days {
  color: #b45309;
  background: var(--color-warn-bg);
}

.goal-streak_solve {
  color: #c2410c;
  background: #fff1e6;
}

.goal-wrong_resolve {
  color: var(--color-ai);
  background: var(--color-ai-soft);
}
</style>
