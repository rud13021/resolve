<script setup>
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

// 메뉴는 기능이 추가될 때마다 여기에 등록한다. (문제·학습기록·AI 메뉴는 최경환 담당 화면 생성 시 추가)
const menus = [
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

      <nav class="nav">
        <RouterLink
          v-for="menu in menus"
          :key="menu.name"
          :to="{ name: menu.name }"
          class="nav-link"
        >
          {{ menu.label }}
        </RouterLink>
      </nav>

      <div class="actions">
        <template v-if="auth.isLoggedIn">
          <RouterLink :to="{ name: 'mypage' }" class="nav-link">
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
  gap: 32px;
  max-width: var(--content-width);
  height: 60px;
  margin: 0 auto;
  padding: 0 20px;
}

.logo {
  font-size: 20px;
  font-weight: 800;
  color: var(--color-primary);
}

.nav {
  display: flex;
  gap: 4px;
  flex: 1;
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.nav-link {
  padding: 6px 12px;
  border-radius: 6px;
  color: var(--color-text-sub);
  font-weight: 500;
}

.nav-link:hover,
.nav-link.router-link-active {
  color: var(--color-text);
  background: var(--color-bg);
}

.btn-primary {
  padding: 6px 14px;
  border-radius: 6px;
  background: var(--color-primary);
  color: #fff;
  font-weight: 600;
}

.btn-text {
  padding: 6px 12px;
  border: none;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  cursor: pointer;
}
</style>
