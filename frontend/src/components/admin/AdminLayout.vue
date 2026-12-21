<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ADMIN_MENUS } from '@/constants/admin'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'

/**
 * 관리자 화면 레이아웃 (/admin/**, PC 기준 1280px 이상).
 * 일반 화면의 헤더 · 푸터 대신 왼쪽 사이드바 + 상단 바를 쓴다. (App.vue 가 meta.layout === 'admin' 이면 이것을 렌더링)
 * 1024px 미만이면 사이드바를 아이콘만 남기고 접는다. 상단 바의 버튼으로 펼치거나 접을 수 있다.
 */
const auth = useAuthStore()
const membership = useMembershipStore()
const route = useRoute()
const router = useRouter()

const NARROW_QUERY = '(max-width: 1023px)'
const media = window.matchMedia(NARROW_QUERY)
const collapsed = ref(media.matches)
const onMediaChange = (event) => (collapsed.value = event.matches)
onMounted(() => media.addEventListener('change', onMediaChange))
onBeforeUnmount(() => media.removeEventListener('change', onMediaChange))

const currentMenu = computed(() => ADMIN_MENUS.find((menu) => menu.match.includes(route.name)))
const pageTitle = computed(() => route.meta.adminTitle ?? currentMenu.value?.label ?? '관리자')

async function logout() {
  membership.reset()
  await auth.logout()
  router.push({ name: 'home' })
}
</script>

<template>
  <div class="admin-shell" :class="{ collapsed }">
    <aside class="sidebar" aria-label="관리자 메뉴">
      <RouterLink :to="{ name: 'admin-dashboard' }" class="brand" aria-label="관리자 대시보드">
        <span class="brand-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4">
            <path d="M5 19L12 5l7 14" stroke-linecap="round" stroke-linejoin="round" />
            <circle cx="12" cy="14" r="2.2" fill="currentColor" stroke="none" />
          </svg>
        </span>
        <span class="brand-text">Re:Solve <small>관리자</small></span>
      </RouterLink>

      <nav class="menu">
        <RouterLink
          v-for="menu in ADMIN_MENUS"
          :key="menu.name"
          :to="{ name: menu.name }"
          class="menu-item"
          :class="{ active: currentMenu?.name === menu.name }"
          :aria-current="currentMenu?.name === menu.name ? 'page' : undefined"
          :title="collapsed ? menu.label : undefined"
        >
          <svg
            class="menu-icon"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            aria-hidden="true"
          >
            <template v-if="menu.icon === 'dashboard'">
              <rect x="3" y="3" width="7" height="9" rx="1.5" />
              <rect x="14" y="3" width="7" height="5" rx="1.5" />
              <rect x="14" y="12" width="7" height="9" rx="1.5" />
              <rect x="3" y="16" width="7" height="5" rx="1.5" />
            </template>
            <template v-else-if="menu.icon === 'members'">
              <circle cx="9" cy="8" r="4" />
              <path d="M2 21c.8-3.8 3.6-6 7-6s6.2 2.2 7 6" stroke-linecap="round" />
              <path d="M16 4.5a3.5 3.5 0 0 1 0 7M19 15c1.6.8 2.6 2.8 3 5" stroke-linecap="round" />
            </template>
            <template v-else-if="menu.icon === 'reports'">
              <path d="M5 21V4" stroke-linecap="round" />
              <path d="M5 4h11l-2 4 2 4H5" stroke-linejoin="round" />
            </template>
            <template v-else-if="menu.icon === 'problems'">
              <rect x="4" y="3" width="16" height="18" rx="2" />
              <path d="M8 8h8M8 12h8M8 16h5" stroke-linecap="round" />
            </template>
            <template v-else-if="menu.icon === 'ai'">
              <rect x="5" y="5" width="14" height="14" rx="2" />
              <path
                d="M9 2v3M15 2v3M9 19v3M15 19v3M2 9h3M2 15h3M19 9h3M19 15h3"
                stroke-linecap="round"
              />
              <path d="M9 15l3-6 3 6M10 13h4" stroke-linecap="round" stroke-linejoin="round" />
            </template>
            <template v-else-if="menu.icon === 'learning'">
              <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" stroke-linecap="round" />
            </template>
            <template v-else-if="menu.icon === 'challenges'">
              <path d="M8 21h8M12 17v4" stroke-linecap="round" />
              <path d="M7 4h10v5a5 5 0 0 1-10 0z" stroke-linejoin="round" />
              <path d="M7 6H4a3 3 0 0 0 3 4M17 6h3a3 3 0 0 1-3 4" stroke-linecap="round" />
            </template>
            <template v-else-if="menu.icon === 'payments'">
              <rect x="2" y="5" width="20" height="14" rx="2" />
              <path d="M2 10h20M6 15h4" stroke-linecap="round" />
            </template>
            <template v-else-if="menu.icon === 'operations'">
              <path d="M4 6h3M11 6h9M4 12h9M17 12h3M4 18h1M9 18h11" stroke-linecap="round" />
              <circle cx="9" cy="6" r="2" />
              <circle cx="15" cy="12" r="2" />
              <circle cx="7" cy="18" r="2" />
            </template>
            <template v-else-if="menu.icon === 'audit'">
              <path
                d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"
                stroke-linejoin="round"
              />
              <path d="M14 3v6h6M8 13h8M8 17h5" stroke-linecap="round" stroke-linejoin="round" />
            </template>
            <template v-else>
              <path d="M4 5h16v11H8l-4 4z" stroke-linejoin="round" />
              <path d="M8 9h8M8 12h5" stroke-linecap="round" />
            </template>
          </svg>
          <span class="menu-label">{{ menu.label }}</span>
        </RouterLink>
      </nav>
    </aside>

    <div class="admin-main">
      <header class="topbar">
        <button
          type="button"
          class="collapse-btn"
          :aria-label="collapsed ? '메뉴 펼치기' : '메뉴 접기'"
          :aria-expanded="!collapsed"
          @click="collapsed = !collapsed"
        >
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            aria-hidden="true"
          >
            <path d="M4 7h16M4 12h16M4 17h16" stroke-linecap="round" />
          </svg>
        </button>
        <h1 class="topbar-title">{{ pageTitle }}</h1>
        <div class="topbar-actions">
          <span class="admin-name">
            <span class="admin-avatar" aria-hidden="true">
              {{ (auth.member?.nickname ?? '관').slice(0, 1) }}
            </span>
            {{ auth.member?.nickname ?? '관리자' }}
          </span>
          <RouterLink :to="{ name: 'home' }" class="btn btn-secondary btn-sm">
            서비스로 돌아가기
          </RouterLink>
          <button type="button" class="btn btn-secondary btn-sm" @click="logout">로그아웃</button>
        </div>
      </header>

      <main class="admin-content">
        <slot />
      </main>
    </div>
  </div>
</template>

<style scoped>
.admin-shell {
  --sidebar-width: 232px;
  display: flex;
  min-height: 100vh;
  background: var(--color-bg);
}

.admin-shell.collapsed {
  --sidebar-width: 68px;
}

.sidebar {
  position: sticky;
  top: 0;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  width: var(--sidebar-width);
  height: 100vh;
  border-right: 1px solid var(--color-border);
  background: var(--color-surface);
  transition: width 0.18s ease;
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  padding: 0 18px;
  border-bottom: 1px solid var(--color-border);
  white-space: nowrap;
}

.brand-mark {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--color-primary);
  color: #fff;
}

.brand-mark svg {
  width: 20px;
  height: 20px;
}

.brand-text {
  font-size: 16px;
  font-weight: 800;
  letter-spacing: -0.02em;
}

.brand-text small {
  margin-left: 2px;
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 700;
}

.menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px 10px;
}

.menu-item {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 42px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  color: var(--color-text-sub);
  font-size: 14.5px;
  font-weight: 600;
  white-space: nowrap;
}

.menu-item:hover {
  background: var(--color-surface-subtle);
  color: var(--color-text);
}

.menu-item.active {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.menu-icon {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
}

.collapsed .brand-text,
.collapsed .menu-label {
  display: none;
}

.collapsed .brand {
  padding: 0 18px;
}

.admin-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 64px;
  padding: 0 24px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
}

.collapse-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  border-radius: var(--radius-sm);
  background: none;
  color: var(--color-text-sub);
  cursor: pointer;
}

.collapse-btn:hover {
  background: var(--color-surface-subtle);
}

.collapse-btn svg {
  width: 20px;
  height: 20px;
}

.topbar-title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.admin-name {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-right: 4px;
  font-size: 14px;
  font-weight: 600;
}

.admin-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 800;
}

.btn-sm {
  min-height: 36px;
  padding: 0 12px;
  font-size: 13.5px;
}

.admin-content {
  flex: 1;
  width: 100%;
  padding: 24px;
}
</style>
