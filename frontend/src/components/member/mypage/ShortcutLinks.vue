<script setup>
import { RouterLink } from 'vue-router'

/** 바로가기. (학습 기록만 따로 보는 화면은 라우터에 없어 대시보드로 대신한다) */
const LINKS = [
  { to: { name: 'wrong-notes' }, icon: '📝', label: '오답노트', desc: '틀린 문제 다시 보기' },
  { to: { name: 'dashboard' }, icon: '📊', label: '대시보드', desc: '학습 기록 · 분석' },
  { to: { name: 'my-likes' }, icon: '♥', label: '좋아요한 글', desc: '다시 읽을 글' },
  { to: { name: 'my-follows' }, icon: '👥', label: '팔로워 · 팔로잉', desc: '함께 공부하는 친구' },
]
</script>

<template>
  <nav class="shortcuts" aria-label="바로가기">
    <RouterLink v-for="link in LINKS" :key="link.label" :to="link.to" class="shortcut">
      <span class="icon" aria-hidden="true">{{ link.icon }}</span>
      <span class="label">{{ link.label }}</span>
      <span class="desc">{{ link.desc }}</span>
    </RouterLink>
  </nav>
</template>

<style scoped>
.shortcuts {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.shortcut {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  transition:
    border-color 0.15s ease,
    box-shadow 0.15s ease;
}

.shortcut:hover {
  border-color: var(--color-primary-border);
  box-shadow: var(--shadow-sm);
}

.icon {
  font-size: 20px;
}

.label {
  font-weight: 700;
}

.desc {
  font-size: 12px;
  color: var(--color-text-sub);
}

@media (max-width: 600px) {
  .shortcuts {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
