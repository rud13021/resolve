<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  isNavigationFailure,
  NavigationFailureType,
  RouterLink,
  useRoute,
  useRouter,
} from 'vue-router'
import { getMember, getMyActivitySummary } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { formatDate } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import ActivityTab from '@/components/member/mypage/ActivityTab.vue'
import ProfileTab from '@/components/member/mypage/ProfileTab.vue'
import AccountTab from '@/components/member/mypage/AccountTab.vue'

/**
 * 마이페이지. 요약 카드는 위에 고정하고, 그 아래를 탭 3개(내 활동 · 프로필 · 계정)로 나눈다.
 * 탭은 URL 쿼리 ?tab=activity|profile|account 로 유지한다. (기본 activity)
 * 영역마다 따로 불러오므로 한 곳이 실패해도 나머지는 보인다.
 */
const TABS = [
  { value: 'activity', label: '내 활동', component: ActivityTab },
  { value: 'profile', label: '프로필', component: ProfileTab },
  { value: 'account', label: '계정', component: AccountTab },
]

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

/* ───── 프로필 불러오기 ─────
 * 화면에 들어오면 저장된 정보(auth.member)로 먼저 보여 주고, 서버에서 최신 정보를 받아 다시 채운다.
 * 이번 방문에서 최신 정보를 받기 전에는 프로필 · 아이디 폼을 잠근다. (오래된 값으로 덮어쓰지 않게)
 * 비밀번호 변경과 탈퇴는 서버가 직접 확인하므로 잠그지 않는다. */
const loading = ref(true)
const loadError = ref('')
const profileReady = ref(false)
const member = computed(() => auth.member)
const followCounts = ref(null)

async function loadProfile() {
  loading.value = true
  loadError.value = ''
  try {
    const me = await auth.fetchMe()
    profileReady.value = true
    loadFollowCounts(me.memberId)
  } catch (error) {
    loadError.value = getErrorMessage(error, '회원 정보를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

/** 팔로잉 · 팔로워 수 (실패해도 마이페이지는 그대로 보여준다) */
async function loadFollowCounts(memberId) {
  try {
    const { data } = await getMember(memberId)
    followCounts.value = { following: data.followingCount, follower: data.followerCount }
  } catch {
    followCounts.value = null
  }
}

/* ───── 활동 수 (글 · 댓글 · 받은 좋아요 · 좋아요한 글) ───── */
const activity = ref(null)
const activityLoading = ref(true)
const activityError = ref(false)

async function loadActivity() {
  activityLoading.value = true
  activityError.value = false
  try {
    const { data } = await getMyActivitySummary()
    activity.value = data
  } catch {
    activityError.value = true
  } finally {
    activityLoading.value = false
  }
}

onMounted(() => {
  loadProfile()
  loadActivity()
})

/* ───── 요약 카드 ───── */
// 이모지 닉네임(서로게이트 쌍)이 반쪽으로 깨지지 않게 글자 단위로 첫 글자를 뽑는다.
const avatarChar = computed(() => Array.from(member.value?.nickname ?? '')[0] ?? '?')
const providerLabel = computed(() => (member.value?.provider === 'GOOGLE' ? 'Google' : '이메일'))

/**
 * 숫자를 누르면 내 활동 탭의 해당 목록으로. 스크롤은 내 활동 탭이 맞춘다.
 * 같은 목록을 다시 누르면 주소가 같아 이동이 없으므로 여기서 직접 스크롤한다.
 */
async function goSection(section) {
  const failure = await router.push({ query: { tab: 'activity', section } })
  if (isNavigationFailure(failure, NavigationFailureType.duplicated)) {
    document
      .getElementById(section === 'comments' ? 'my-comments' : 'my-boards')
      ?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}

/* ───── 탭 ───── */
const activeTab = computed(() =>
  TABS.some((t) => t.value === route.query.tab) ? route.query.tab : 'activity',
)
const activeComponent = computed(() => TABS.find((t) => t.value === activeTab.value).component)
// 탭마다 받는 props 만 넘긴다. (내 활동 탭은 회원 정보 잠금과 상관없다)
const activeProps = computed(() => {
  if (activeTab.value === 'profile')
    return { profileReady: profileReady.value, loading: loading.value }
  if (activeTab.value === 'account') return { profileReady: profileReady.value }
  return {}
})
const tabButtons = ref({})

/** 탭 전환. 프로필 탭에 저장하지 않은 내용이 있으면 ProfileTab 이 확인창을 띄우고, 취소하면 그대로 남는다. */
async function selectTab(tab, focus = false) {
  if (tab !== activeTab.value) {
    await router.push({ query: tab === 'activity' ? {} : { tab } })
  }
  if (focus) tabButtons.value[activeTab.value]?.focus()
}

/** 방향키 · Home · End 로 탭 이동 (WAI-ARIA Tabs, 자동 활성화) */
function onTabKeydown(event) {
  const index = TABS.findIndex((t) => t.value === activeTab.value)
  const last = TABS.length - 1
  const next = {
    ArrowRight: index === last ? 0 : index + 1,
    ArrowLeft: index === 0 ? last : index - 1,
    Home: 0,
    End: last,
  }[event.key]
  if (next === undefined) return
  event.preventDefault()
  selectTab(TABS[next].value, true)
}
</script>

<template>
  <section class="mypage">
    <h1 class="page-title">마이페이지</h1>
    <p class="page-desc">학습 현황과 내 활동을 보고, 프로필과 계정을 관리해요.</p>

    <div v-if="loading && !member" class="card state-box">회원 정보를 불러오는 중…</div>

    <div v-else-if="loadError && !member" class="card state-box">
      <p>{{ loadError }}</p>
      <button class="btn btn-secondary" type="button" @click="loadProfile">다시 시도</button>
    </div>

    <template v-else-if="member">
      <!-- 저장된 정보는 있지만 최신 정보를 불러오지 못했을 때: 수정은 잠그고 다시 시도하게 한다. -->
      <div v-if="loadError" class="alert alert-error load-warning" role="alert">
        <p>최신 회원 정보를 불러오지 못해 수정할 수 없어요. {{ loadError }}</p>
        <button class="btn btn-secondary" type="button" :disabled="loading" @click="loadProfile">
          {{ loading ? '불러오는 중…' : '다시 시도' }}
        </button>
      </div>

      <!-- 프로필 요약 -->
      <div class="card summary">
        <div class="summary-top">
          <div class="avatar" aria-hidden="true">{{ avatarChar }}</div>
          <div class="summary-body">
            <p class="nickname">{{ member.nickname }}</p>
            <p class="meta">
              {{ member.name }} · {{ member.email }}
              <span v-if="member.loginId"> · 아이디 {{ member.loginId }}</span>
            </p>
            <p class="meta">
              {{ member.schoolLevel }} {{ member.grade ?? '' }}
              <span v-if="member.targetLevel"> · 목표: {{ member.targetLevel }}</span>
              · 하루 {{ member.dailyGoalCount }}문항
            </p>
            <p class="meta">
              <span class="provider" :class="{ google: member.provider === 'GOOGLE' }">
                {{ providerLabel }} 가입
              </span>
              <span v-if="member.createdAt"> · {{ formatDate(member.createdAt) }} 가입</span>
            </p>
            <p v-if="followCounts" class="follow-counts">
              <RouterLink :to="{ name: 'my-follows', query: { type: 'follower' } }">
                <strong>{{ followCounts.follower }}</strong> 팔로워
              </RouterLink>
              <RouterLink :to="{ name: 'my-follows', query: { type: 'following' } }">
                <strong>{{ followCounts.following }}</strong> 팔로잉
              </RouterLink>
            </p>
          </div>
        </div>

        <!-- 활동 수: 숫자를 누르면 내 활동 탭의 목록으로 간다. -->
        <div class="activity-stats">
          <p v-if="activityLoading && !activity" class="activity-state" role="status">
            활동 수를 불러오는 중…
          </p>
          <p v-else-if="activityError && !activity" class="activity-state" role="alert">
            활동 수를 불러오지 못했어요.
            <button type="button" class="btn-link" @click="loadActivity">다시 시도</button>
          </p>
          <template v-else-if="activity">
            <RouterLink
              v-slot="{ href }"
              :to="{ query: { tab: 'activity', section: 'boards' } }"
              custom
            >
              <a :href="href" class="stat" @click.prevent="goSection('boards')">
                <strong>{{ activity.boardCount }}</strong>
                <span>작성한 글</span>
              </a>
            </RouterLink>
            <RouterLink
              v-slot="{ href }"
              :to="{ query: { tab: 'activity', section: 'comments' } }"
              custom
            >
              <a :href="href" class="stat" @click.prevent="goSection('comments')">
                <strong>{{ activity.commentCount }}</strong>
                <span>작성한 댓글</span>
              </a>
            </RouterLink>
            <RouterLink
              v-slot="{ href }"
              :to="{ query: { tab: 'activity', section: 'boards' } }"
              custom
            >
              <a :href="href" class="stat" @click.prevent="goSection('boards')">
                <strong>{{ activity.receivedLikeCount }}</strong>
                <span>받은 좋아요</span>
              </a>
            </RouterLink>
            <RouterLink :to="{ name: 'my-likes' }" class="stat">
              <strong>{{ activity.likedBoardCount }}</strong>
              <span><span class="heart" aria-hidden="true">♥</span> 좋아요한 글</span>
            </RouterLink>
          </template>
        </div>
      </div>

      <!-- 탭 -->
      <div class="tabs" role="tablist" aria-label="마이페이지 메뉴">
        <button
          v-for="tab in TABS"
          :id="`mypage-tab-${tab.value}`"
          :key="tab.value"
          :ref="(el) => (tabButtons[tab.value] = el)"
          type="button"
          role="tab"
          class="tab"
          :class="{ active: activeTab === tab.value }"
          :aria-selected="activeTab === tab.value"
          :aria-controls="`mypage-panel-${tab.value}`"
          :tabindex="activeTab === tab.value ? 0 : -1"
          @click="selectTab(tab.value)"
          @keydown="onTabKeydown"
        >
          {{ tab.label }}
        </button>
      </div>

      <div
        :id="`mypage-panel-${activeTab}`"
        class="tab-panel"
        role="tabpanel"
        :aria-labelledby="`mypage-tab-${activeTab}`"
        tabindex="0"
      >
        <component :is="activeComponent" :key="activeTab" v-bind="activeProps" />
      </div>
    </template>
  </section>
</template>

<style scoped>
.mypage {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 760px;
  margin: 0 auto;
}

.mypage .page-desc {
  margin-bottom: 8px;
}

.summary-top {
  display: flex;
  align-items: center;
  gap: 20px;
}

.avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  font-size: 26px;
  font-weight: 700;
}

.summary-body {
  min-width: 0;
}

.nickname {
  margin: 0 0 4px;
  font-size: 20px;
  font-weight: 700;
  word-break: break-all;
}

.meta {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
  word-break: break-all;
}

.provider {
  font-weight: 600;
}

.provider.google {
  color: var(--color-primary);
}

.follow-counts {
  display: flex;
  gap: 16px;
  margin: 8px 0 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.follow-counts a:hover {
  color: var(--color-primary);
}

.follow-counts strong {
  color: var(--color-text);
}

.activity-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.activity-state {
  grid-column: 1 / -1;
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
  text-align: center;
}

.stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 8px 4px;
  border-radius: var(--radius-sm);
  color: var(--color-text-sub);
  font-size: 13px;
}

.stat strong {
  color: var(--color-text);
  font-size: 20px;
}

.stat:hover {
  background: var(--color-bg);
}

.stat:hover strong {
  color: var(--color-primary);
}

.heart {
  color: var(--color-danger);
}

.load-warning {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.load-warning p {
  margin: 0;
}

.load-warning .btn {
  flex-shrink: 0;
}

/* 탭: 좁은 화면에서는 가로로 스크롤한다. */
.tabs {
  display: flex;
  gap: 4px;
  overflow-x: auto;
  border-bottom: 1px solid var(--color-border);
  scrollbar-width: none;
}

.tabs::-webkit-scrollbar {
  display: none;
}

.tab {
  flex-shrink: 0;
  margin-bottom: -1px;
  padding: 10px 18px;
  border: none;
  border-bottom: 2px solid transparent;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.tab:hover {
  color: var(--color-text);
}

.tab.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-primary);
}

.tab:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: -2px;
  border-radius: 6px 6px 0 0;
}

.tab-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tab-panel:focus-visible {
  outline: 2px solid var(--color-primary-border);
  outline-offset: 4px;
  border-radius: var(--radius-sm);
}

@media (max-width: 600px) {
  .summary-top {
    align-items: flex-start;
  }

  .activity-stats {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
