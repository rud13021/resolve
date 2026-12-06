<script setup>
import { BOARD_TYPE_LABEL } from '@/constants/board'

defineProps({ type: { type: String, required: true } })
</script>

<template>
  <span class="badge" :class="`badge-${type.toLowerCase()}`">{{
    BOARD_TYPE_LABEL[type] ?? type
  }}</span>
</template>

<style scoped>
.badge {
  display: inline-block;
  flex-shrink: 0;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.badge-question {
  background: #fff4e6;
  color: #d9480f;
}

.badge-solution {
  background: #e7f5ff;
  color: #1971c2;
}

.badge-free {
  background: #f1f3f5;
  color: #495057;
}
</style>
