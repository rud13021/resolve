<script setup>
import { RouterLink } from 'vue-router'
</script>

<template>
  <footer class="footer">
    <div class="footer-inner">
      <div class="footer-brand">
        <RouterLink :to="{ name: 'home' }" class="brand">
          <span class="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4">
              <path d="M5 19L12 5l7 14" stroke-linecap="round" stroke-linejoin="round" />
              <circle cx="12" cy="14" r="2.2" fill="currentColor" stroke="none" />
            </svg>
          </span>
          <span class="brand-text">Re<span class="brand-colon">:</span>Solve</span>
        </RouterLink>
        <p class="brand-desc">지식 그래프 개념 역추적 · 손글씨 Vision AI 수학 성장 플랫폼</p>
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
      <p>
        © 2026 Re:Solve · SSAFY Final Project · Knowledge Graph &amp; Vision AI · Built by
        <strong>최경환 · 김영효</strong>
      </p>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  margin-top: 32px;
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
  padding: 28px 20px 20px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 7px;
  background: linear-gradient(135deg, #2f54eb 0%, #5b21b6 100%);
  color: #ffffff;
}

.brand-mark svg {
  width: 14px;
  height: 14px;
}

.brand-text {
  font-size: 16.5px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--color-text);
}

.brand-colon {
  color: var(--color-primary);
}

.brand-desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.footer-links {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 18px;
}

.footer-links a {
  color: var(--color-text-sub);
  font-weight: 600;
  transition: color 0.15s ease;
}

.footer-links a:hover {
  color: var(--color-primary);
}

.footer-bottom {
  max-width: var(--content-width);
  margin: 0 auto;
  padding: 14px 20px 24px;
  border-top: 1px solid var(--color-border);
  text-align: center;
  font-size: 12px;
  color: var(--color-text-muted);
}

.footer-bottom p {
  margin: 0;
}

@media (max-width: 640px) {
  .footer-inner {
    flex-direction: column;
    align-items: flex-start;
    padding: 22px 16px 16px;
    gap: 14px;
  }

  .footer-bottom {
    padding: 12px 16px 20px;
    text-align: left;
  }
}
</style>
