<script setup>
import { RouterLink } from 'vue-router'
</script>

<template>
  <footer class="footer">
    <div class="footer-inner">
      <div class="footer-brand">
        <RouterLink :to="{ name: 'home' }" class="brand-name">Re:Solve</RouterLink>
        <p class="brand-desc">개념 역추적 · AI 첨삭 수학 성장 플랫폼</p>
      </div>

      <nav class="footer-links" aria-label="하단 바로가기">
        <RouterLink :to="{ name: 'diagnostic' }">3분 진단</RouterLink>
        <RouterLink :to="{ name: 'trails' }">개념 트레일</RouterLink>
        <RouterLink :to="{ name: 'problems' }">문제은행</RouterLink>
        <RouterLink :to="{ name: 'wrong-notes' }">오답 클리닉</RouterLink>
        <RouterLink :to="{ name: 'boards' }">커뮤니티</RouterLink>
        <RouterLink :to="{ name: 'challenges' }">챌린지</RouterLink>
      </nav>
    </div>

    <div class="footer-bottom">
      <p>© 2026 Re:Solve · SSAFY Final Project · Knowledge Graph &amp; Vision AI</p>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  background: var(--color-surface);
  border-top: 1px solid var(--color-border);
  font-size: 13px;
  color: var(--color-text-sub);
}

.footer-inner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  max-width: var(--content-width);
  margin: 0 auto;
  padding: 24px 20px 18px;
}

.brand-name {
  font-size: 16px;
  font-weight: 800;
  color: var(--color-primary);
  text-decoration: none;
}

.brand-desc {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.footer-links {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
}

.footer-links a {
  color: var(--color-text-sub);
  text-decoration: none;
  font-weight: 500;
}

.footer-links a:hover {
  color: var(--color-primary);
}

.footer-bottom {
  max-width: var(--content-width);
  margin: 0 auto;
  padding: 12px 20px 22px;
  border-top: 1px solid var(--color-border);
  text-align: center;
  font-size: 12px;
}

.footer-bottom p {
  margin: 0;
}
</style>
