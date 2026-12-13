<script setup>
import { computed } from 'vue'

/**
 * 상대와 나의 팔로우 관계 배지.
 * - 서로 팔로우: "맞팔로우"
 * - 상대만 나를 팔로우: "나를 팔로우함"
 * - 그 밖에는 아무것도 보여 주지 않는다.
 */
const props = defineProps({
  followedByMe: { type: Boolean, default: false },
  followsMe: { type: Boolean, default: false },
})

const label = computed(() => {
  if (!props.followsMe) return ''
  return props.followedByMe ? '맞팔로우' : '나를 팔로우함'
})
</script>

<template>
  <span v-if="label" class="relation-badge" :class="{ mutual: followedByMe }">{{ label }}</span>
</template>

<style scoped>
.relation-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  vertical-align: middle;
}

.relation-badge.mutual {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}
</style>
