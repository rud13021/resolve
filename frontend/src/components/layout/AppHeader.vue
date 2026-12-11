<script setup>
import { ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const drawerOpen = ref(false)

const menus = [
  { name: 'diagnostic', label: '3분 진단' },
  { name: 'trails', label: '개념 트레일' },
  { name: 'problems', label: '문제은행' },
  { name: 'wrong-notes', label: '오답 클리닉' },
  { name: 'dashboard', label: '대시보드' },
  { name: 'boards', label: '커뮤니티' },
  { name: 'challenges', label: '챌린지' },
]

// 모바일 하단 고정 탭바 (핵심 5개 동선)
const mobileTabs = [
  { name: 'home', label: '홈' },
  { name: 'diagnostic', label: '3분진단' },
  { name: 'trails', label: '트레일' },
  { name: 'wrong-notes', label: '오답' },
  { name: 'dashboard', label: '대시보드' },
]

// 드로어(더보기)에 표시할 보조 메뉴
const drawerExtraMenus = [
  { name: 'problems', label: '문제은행', desc: '중·고·대학 1,951문항 필터 검색' },
  { name: 'boards', label: '수학 질문방', desc: '문제 태그 질문 · 풀이 공유' },
  { name: 'challenges', label: '학습 챌린지', desc: '매일 꾸준히 목표 달성하기' },
  { name: 'member-search', label: '회원 찾기', desc: '닉네임으로 친구를 찾아 팔로우하기' },
]

function closeDrawer() {
  drawerOpen.value = false
}

async function logout() {
  closeDrawer()
  await auth.logout()
  router.push({ name: 'home' })
}

watch(() => route.fullPath, closeDrawer)
</script>

<template>
  <header class="header">
    <div class="header-inner">
      <RouterLink :to="{ name: 'home' }" class="brand" aria-label="Re:Solve 홈">
        <span class="brand-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4">
            <path d="M5 19L12 5l7 14" stroke-linecap="round" stroke-linejoin="round" />
            <circle cx="12" cy="14" r="2.2" fill="currentColor" stroke="none" />
          </svg>
        </span>
        <span class="brand-text">Re<span class="brand-colon">:</span>Solve</span>
      </RouterLink>

      <!-- 데스크톱 내비게이션 -->
      <nav class="nav" aria-label="주요 메뉴">
        <RouterLink v-for="menu in menus" :key="menu.name" :to="{ name: menu.name }" class="nav-link">
          {{ menu.label }}
        </RouterLink>
        <RouterLink v-if="auth.isAdmin" :to="{ name: 'admin-boards' }" class="nav-link admin-link">
          관리자
        </RouterLink>
      </nav>

      <!-- 데스크톱 우측 액션 -->
      <div class="actions">
        <RouterLink
          :to="{ name: 'member-search' }"
          class="icon-link"
          aria-label="회원 찾기"
          title="회원 찾기"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <circle cx="10" cy="8" r="4" />
            <path d="M3 20c.8-3.6 3.6-6 7-6 1.3 0 2.5.3 3.5.9" stroke-linecap="round" />
            <circle cx="17.5" cy="16.5" r="3" />
            <path d="M19.7 18.7 22 21" stroke-linecap="round" />
          </svg>
        </RouterLink>
        <template v-if="auth.isLoggedIn">
          <RouterLink :to="{ name: 'mypage' }" class="user-chip">
            <span class="user-avatar" aria-hidden="true">
              {{ (auth.member?.nickname ?? '회').slice(0, 1) }}
            </span>
            <span class="user-name">{{ auth.member?.nickname ?? '마이페이지' }}</span>
          </RouterLink>
          <button type="button" class="btn-logout" @click="logout">로그아웃</button>
        </template>
        <template v-else>
          <RouterLink :to="{ name: 'login' }" class="nav-link login-link">로그인</RouterLink>
          <RouterLink :to="{ name: 'signup' }" class="signup-btn">시작하기</RouterLink>
        </template>
      </div>

      <!-- 모바일 우측 액션 (로그인/프로필 + 전체 메뉴 토글) -->
      <div class="mobile-actions">
        <RouterLink v-if="auth.isLoggedIn" :to="{ name: 'mypage' }" class="mobile-profile-btn">
          <span class="user-avatar sm">{{ (auth.member?.nickname ?? '회').slice(0, 1) }}</span>
        </RouterLink>
        <RouterLink v-else :to="{ name: 'login' }" class="mobile-login-btn">로그인</RouterLink>

        <button type="button" class="menu-toggle" :aria-expanded="drawerOpen" aria-label="전체 메뉴 열기"
          @click="drawerOpen = !drawerOpen">
          <svg v-if="!drawerOpen" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M4 7h16M4 12h16M4 17h16" stroke-linecap="round" />
          </svg>
          <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M6 6l12 12M18 6l-12 12" stroke-linecap="round" />
          </svg>
        </button>
      </div>
    </div>

    <!-- 모바일 드로어 메뉴 -->
    <Transition name="drawer">
      <div v-if="drawerOpen" class="mobile-drawer-wrap" @click.self="closeDrawer">
        <div class="mobile-drawer">
          <div class="drawer-section">
            <p class="drawer-label">학습 · 커뮤니티</p>
            <RouterLink v-for="item in drawerExtraMenus" :key="item.name" :to="{ name: item.name }" class="drawer-item">
              <strong>{{ item.label }}</strong>
              <span>{{ item.desc }}</span>
            </RouterLink>
          </div>

          <div v-if="auth.isAdmin" class="drawer-section">
            <p class="drawer-label">관리자</p>
            <RouterLink :to="{ name: 'admin-boards' }" class="drawer-item">
              <strong>게시글 관리</strong>
              <span>숨긴 글 확인 · 숨김 해제 · 삭제</span>
            </RouterLink>
          </div>

          <div class="drawer-divider" />

          <div class="drawer-auth">
            <template v-if="auth.isLoggedIn">
              <RouterLink :to="{ name: 'mypage' }" class="btn btn-secondary btn-block">
                {{ auth.member?.nickname ?? '회원' }}님 마이페이지
              </RouterLink>
              <button type="button" class="btn btn-danger btn-block" @click="logout">
                로그아웃
              </button>
            </template>
            <template v-else>
              <RouterLink :to="{ name: 'login' }" class="btn btn-secondary btn-block">
                로그인
              </RouterLink>
              <RouterLink :to="{ name: 'signup' }" class="btn btn-primary btn-block">
                무료로 회원가입
              </RouterLink>
            </template>
          </div>
        </div>
      </div>
    </Transition>
  </header>

  <!-- 모바일 하단 고정 탭바 -->
  <nav class="mobile-bottom-nav" aria-label="모바일 하단 메뉴">
    <RouterLink v-for="tab in mobileTabs" :key="tab.name" :to="{ name: tab.name }" class="bottom-tab"
      :class="{ 'is-exact-home': tab.name === 'home' }">
      <span class="tab-icon" aria-hidden="true">
        <!-- 홈 -->
        <svg v-if="tab.name === 'home'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1v-9.5z" stroke-linejoin="round" />
        </svg>
        <!-- 3분 진단 -->
        <svg v-else-if="tab.name === 'diagnostic'" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="2">
          <path d="M13 2L4 14h7l-1 8 10-12h-7l0-8z" stroke-linejoin="round" />
        </svg>
        <!-- 개념 트레일 -->
        <svg v-else-if="tab.name === 'trails'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="6" cy="18" r="2.5" />
          <circle cx="12" cy="11" r="2.5" />
          <circle cx="18" cy="6" r="2.5" />
          <path d="M7.8 16L10.3 13M13.8 9.2L16.2 7.5" stroke-linecap="round" />
        </svg>
        <!-- 오답 클리닉 -->
        <svg v-else-if="tab.name === 'wrong-notes'" viewBox="0 0 24 24" fill="none" stroke="currentColor"
          stroke-width="2">
          <path d="M9 11l2.5 2.5L16 9" stroke-linecap="round" stroke-linejoin="round" />
          <rect x="4" y="4" width="16" height="16" rx="3" />
        </svg>
        <!-- 대시보드 -->
        <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <path d="M5 19V11M12 19V5M19 19v-8" stroke-linecap="round" />
        </svg>
      </span>
      <span class="tab-label">{{ tab.label }}</span>
    </RouterLink>
  </nav>
</template>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: rgba(255, 255, 255, 0.88);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--color-border);
}

.header-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  max-width: var(--content-width);
  height: 64px;
  margin: 0 auto;
  padding: 0 20px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  flex-shrink: 0;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: linear-gradient(135deg, #2f54eb 0%, #5b21b6 100%);
  color: #ffffff;
  box-shadow: 0 4px 10px -2px rgba(47, 84, 235, 0.45);
}

.brand-mark svg {
  width: 18px;
  height: 18px;
}

.brand-text {
  font-size: 19px;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--color-text);
}

.brand-colon {
  color: var(--color-primary);
}

.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
}

.nav-link {
  padding: 8px 12px;
  border-radius: 9px;
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.nav-link:hover {
  color: var(--color-text);
  background: var(--color-surface-subtle);
}

.nav-link.router-link-active {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.admin-link {
  margin-left: auto;
}

.icon-link {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 9px;
  color: var(--color-text-sub);
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.icon-link svg {
  width: 20px;
  height: 20px;
}

.icon-link:hover {
  color: var(--color-text);
  background: var(--color-surface-subtle);
}

.icon-link.router-link-active {
  color: var(--color-primary);
  background: var(--color-primary-soft);
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px 4px 5px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  font-size: 13.5px;
  font-weight: 600;
  color: var(--color-text);
  transition: border-color 0.15s ease;
}

.user-chip:hover {
  border-color: var(--color-primary);
}

.user-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12.5px;
  font-weight: 800;
}

.user-avatar.sm {
  width: 32px;
  height: 32px;
  font-size: 13px;
}

.btn-logout {
  padding: 7px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13.5px;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
}

.btn-logout:hover {
  color: var(--color-danger);
  background: var(--color-danger-bg);
}

.signup-btn {
  display: inline-flex;
  align-items: center;
  height: 38px;
  padding: 0 16px;
  border-radius: 10px;
  background: var(--color-primary);
  color: #ffffff;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  box-shadow: var(--shadow-xs);
  transition:
    background-color 0.15s ease,
    box-shadow 0.15s ease;
}

.signup-btn:hover {
  background: var(--color-primary-hover);
  box-shadow: var(--shadow-primary);
}

/* 모바일 요소는 데스크톱에서 숨김 */
.mobile-actions,
.mobile-bottom-nav,
.mobile-drawer-wrap {
  display: none;
}

@media (max-width: 960px) {
  .nav {
    gap: 1px;
  }

  .nav-link {
    padding: 7px 9px;
    font-size: 13.5px;
  }
}

@media (max-width: 860px) {
  .header-inner {
    height: 56px;
    padding: 0 16px;
  }

  .nav,
  .actions {
    display: none;
  }

  .mobile-actions {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .mobile-login-btn {
    padding: 6px 12px;
    border-radius: 8px;
    background: var(--color-primary-soft);
    color: var(--color-primary);
    font-size: 13.5px;
    font-weight: 700;
    white-space: nowrap;
  }

  .mobile-profile-btn {
    display: inline-flex;
    align-items: center;
  }

  .menu-toggle {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 40px;
    height: 40px;
    border: 1px solid var(--color-border);
    border-radius: 10px;
    background: var(--color-surface);
    color: var(--color-text);
    cursor: pointer;
  }

  .menu-toggle svg {
    width: 20px;
    height: 20px;
  }

  .mobile-drawer-wrap {
    display: block;
    position: fixed;
    inset: 56px 0 0 0;
    z-index: 45;
    background: rgba(15, 23, 42, 0.36);
    backdrop-filter: blur(2px);
  }

  .mobile-drawer {
    background: var(--color-surface);
    padding: 16px 16px 24px;
    border-bottom-left-radius: 20px;
    border-bottom-right-radius: 20px;
    box-shadow: var(--shadow-md);
    display: flex;
    flex-direction: column;
    gap: 14px;
  }

  .drawer-section {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .drawer-label {
    margin: 0 0 4px 4px;
    font-size: 12px;
    font-weight: 700;
    color: var(--color-text-muted);
  }

  .drawer-item {
    display: flex;
    flex-direction: column;
    gap: 2px;
    padding: 12px 14px;
    border-radius: 12px;
    background: var(--color-bg);
  }

  .drawer-item strong {
    font-size: 15px;
    color: var(--color-text);
  }

  .drawer-item span {
    font-size: 12.5px;
    color: var(--color-text-sub);
  }

  .drawer-divider {
    height: 1px;
    background: var(--color-border);
  }

  .drawer-auth {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 8px;
  }

  /* 모바일 하단 고정 앱 탭바 */
  .mobile-bottom-nav {
    display: grid;
    grid-template-columns: repeat(5, 1fr);
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 50;
    height: calc(var(--mobile-nav-height) + env(safe-area-inset-bottom, 0px));
    padding-bottom: env(safe-area-inset-bottom, 0px);
    background: rgba(255, 255, 255, 0.96);
    backdrop-filter: blur(14px);
    -webkit-backdrop-filter: blur(14px);
    border-top: 1px solid var(--color-border);
    box-shadow: 0 -4px 16px rgba(15, 23, 42, 0.05);
  }

  .bottom-tab {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    color: var(--color-text-muted);
    font-size: 11px;
    font-weight: 600;
    transition: color 0.15s ease;
  }

  .tab-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 24px;
    height: 24px;
  }

  .tab-icon svg {
    width: 21px;
    height: 21px;
  }

  .bottom-tab.router-link-active:not(.is-exact-home),
  .bottom-tab.router-link-exact-active {
    color: var(--color-primary);
  }
}

.drawer-enter-active,
.drawer-leave-active {
  transition: opacity 0.18s ease;
}

.drawer-enter-from,
.drawer-leave-to {
  opacity: 0;
}
</style>
