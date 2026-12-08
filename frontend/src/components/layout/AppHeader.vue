<script setup>
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

const menus = [
  { name: 'diagnostic', label: '3분 진단' },
  { name: 'trails', label: '개념 트레일' },
  { name: 'problems', label: '문제은행' },
  { name: 'wrong-notes', label: '오답 클리닉' },
  { name: 'dashboard', label: '대시보드' },
  { name: 'boards', label: '커뮤니티' },
  { name: 'challenges', label: '챌린지' },
]

async function logout() {
  await auth.logout()
  router.push({ name: 'home' })
}
</script>

<template>
  <header class="header">
    <div class="header-inner">
      <RouterLink :to="{ name: 'home' }" class="logo">Re:Solve</RouterLink>

      <nav class="nav" aria-label="주요 메뉴">
        <RouterLink v-for="menu in menus" :key="menu.name" :to="{ name: menu.name }" class="nav-link">
          {{ menu.label }}
        </RouterLink>
      </nav>

      <div class="actions">
        <template v-if="auth.isLoggedIn">
          <RouterLink :to="{ name: 'mypage' }" class="nav-link user-link">
            {{ auth.member?.nickname ?? '마이페이지' }}
          </RouterLink>
          <button type="button" class="btn-text" @click="logout">로그아웃</button>
        </template>
        <template v-else>
          <RouterLink :to="{ name: 'login' }" class="nav-link">로그인</RouterLink>
          <RouterLink :to="{ name: 'signup' }" class="btn-primary">회원가입</RouterLink>
        </template>
      </div>
    </div>
  </header>
</template>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 10;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
}

.header-inner {
  display: flex;
  align-items: center;
  gap: 24px;
  max-width: var(--content-width);
  height: 60px;
  margin: 0 auto;
  padding: 0 20px;
}

.logo {
  flex-shrink: 0;
  font-size: 20px;
  font-weight: 800;
  color: var(--color-primary);
  text-decoration: none;
}

.nav {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: 1;
  overflow-x: auto;
  scrollbar-width: none;
}

.nav::-webkit-scrollbar {
  display: none;
}

.actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.nav-link {
  padding: 6px 11px;
  border-radius: 6px;
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  text-decoration: none;
}

.nav-link:hover,
.nav-link.router-link-active {
  color: var(--color-text);
  background: var(--color-bg);
}

.nav-link.router-link-active {
  font-weight: 700;
  color: var(--color-primary);
}

.user-link {
  font-weight: 600;
  color: var(--color-text);
}

.btn-primary {
  padding: 6px 14px;
  border-radius: 6px;
  background: var(--color-primary);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  text-decoration: none;
}

.btn-text {
  padding: 6px 10px;
  border: none;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
}

.btn-text:hover {
  color: var(--color-text);
}
</style>
