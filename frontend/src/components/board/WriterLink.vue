<script setup>
import { RouterLink } from 'vue-router'
import { WITHDRAWN_NICKNAME } from '@/constants/board'

/** 작성자 닉네임 → 회원 프로필 링크 (탈퇴한 회원이면 링크 없이 표시) */
defineProps({ writer: { type: Object, required: true } })
</script>

<template>
  <span v-if="writer.nickname === WITHDRAWN_NICKNAME" class="writer withdrawn">
    {{ writer.nickname }}
  </span>
  <RouterLink
    v-else
    :to="{ name: 'member-profile', params: { memberId: writer.memberId } }"
    class="writer"
  >
    {{ writer.nickname }}
  </RouterLink>
</template>

<style scoped>
.writer {
  font-weight: 600;
  color: var(--color-text);
}

a.writer:hover {
  color: var(--color-primary);
  text-decoration: underline;
}

.withdrawn {
  color: var(--color-text-sub);
  font-weight: 500;
}
</style>
