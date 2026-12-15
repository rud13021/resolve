<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getChallenges } from '@/api/challenge'
import ChallengeCard from '@/components/challenge/ChallengeCard.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAuthStore } from '@/stores/auth'
import { CHALLENGE_CATEGORIES, CHALLENGE_TABS, GOAL_TYPES } from '@/utils/challenge'
import { getErrorMessage } from '@/utils/error'

const PAGE_SIZE = 12

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

/* 탭 · 필터 · 페이지는 URL 쿼리에 둔다 → 새로고침 · 뒤로 가기 해도 같은 목록 (게시판 관례) */
const filters = computed(() => {
  const tab = CHALLENGE_TABS.some((t) => t.value === route.query.tab) ? route.query.tab : 'ongoing'
  return {
    // 내 챌린지는 로그인했을 때만 (비로그인으로 주소에 남아 있으면 진행 중으로 보여 401 을 피한다)
    tab: tab === 'mine' && !auth.isLoggedIn ? 'ongoing' : tab,
    category: CHALLENGE_CATEGORIES.includes(route.query.category) ? route.query.category : undefined,
    goalType: GOAL_TYPES.some((t) => t.value === route.query.goalType)
      ? route.query.goalType
      : undefined,
    page: /^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0,
  }
})

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

function toParams({ tab, category, goalType, page }) {
  const params = { category, goalType, page, size: PAGE_SIZE }
  if (tab === 'mine') params.joined = true
  else params.status = tab
  return params
}

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getChallenges(toParams(filters.value))
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '챌린지를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(filters, load, { immediate: true })

/** 조건을 바꾸면 첫 페이지부터 다시 본다. */
function updateQuery(changes) {
  const next = { ...route.query, ...changes }
  Object.keys(next).forEach((key) => {
    if (next[key] === undefined || next[key] === '' || next[key] === null) delete next[key]
  })
  router.push({ query: next })
}

function goLogin(target) {
  router.push({ name: 'login', query: { redirect: router.resolve(target).fullPath } })
}

function selectTab(tab) {
  if (tab === 'mine' && !auth.isLoggedIn) {
    goLogin({ name: 'challenges', query: { tab: 'mine' } })
    return
  }
  updateQuery({ tab: tab === 'ongoing' ? undefined : tab, page: undefined })
}

function selectCategory(event) {
  updateQuery({ category: event.target.value || undefined, page: undefined })
}

function selectGoalType(goalType) {
  updateQuery({ goalType, page: undefined })
}

function clearFilters() {
  updateQuery({ category: undefined, goalType: undefined, page: undefined })
}

function changePage(page) {
  updateQuery({ page: page === 0 ? undefined : page })
  window.scrollTo({ top: 0 })
}

function goCreate() {
  if (!auth.isLoggedIn) {
    goLogin({ name: 'challenge-new' })
    return
  }
  router.push({ name: 'challenge-new' })
}

const hasFilter = computed(() => !!(filters.value.category || filters.value.goalType))

const emptyMessage = computed(() => {
  if (hasFilter.value) return '조건에 맞는 챌린지가 없어요.'
  switch (filters.value.tab) {
    case 'mine':
      return '아직 참여한 챌린지가 없어요.'
    case 'upcoming':
      return '시작을 기다리는 챌린지가 없어요.'
    case 'ended':
      return '끝난 챌린지가 없어요.'
    default:
      return '지금 진행 중인 챌린지가 없어요. 첫 챌린지를 열어 볼까요?'
  }
})
</script>

<template>
  <section class="challenge-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">학습 습관 챌린지</h1>
        <p class="page-desc">함께 정한 목표를 꾸준히 채워 봐요. 문제를 풀면 진행도가 저절로 올라가요.</p>
      </div>
      <button type="button" class="btn btn-primary" @click="goCreate">+ 챌린지 열기</button>
    </div>

    <div class="tabs" role="tablist" aria-label="챌린지 단계">
      <button
        v-for="tab in CHALLENGE_TABS"
        :key="tab.value"
        type="button"
        role="tab"
        class="tab"
        :class="{ active: filters.tab === tab.value }"
        :aria-selected="filters.tab === tab.value"
        @click="selectTab(tab.value)"
      >
        {{ tab.label }}
      </button>
    </div>

    <div class="filters">
      <label class="category">
        <span class="filter-label">영역</span>
        <select class="input" :value="filters.category ?? ''" @change="selectCategory">
          <option value="">모든 영역</option>
          <option v-for="category in CHALLENGE_CATEGORIES" :key="category" :value="category">
            {{ category }}
          </option>
        </select>
      </label>
      <div class="chips" role="group" aria-label="목표 유형">
        <button
          type="button"
          class="chip"
          :class="{ active: !filters.goalType }"
          :aria-pressed="!filters.goalType"
          @click="selectGoalType(undefined)"
        >
          전체
        </button>
        <button
          v-for="type in GOAL_TYPES"
          :key="type.value"
          type="button"
          class="chip"
          :class="{ active: filters.goalType === type.value }"
          :aria-pressed="filters.goalType === type.value"
          @click="selectGoalType(type.value)"
        >
          <span aria-hidden="true">{{ type.icon }}</span> {{ type.label }}
        </button>
      </div>
    </div>

    <div v-if="loading" class="card-grid" aria-busy="true" aria-label="챌린지를 불러오는 중">
      <div v-for="n in 4" :key="n" class="skeleton card-skeleton" />
    </div>

    <div v-else-if="errorMessage" class="state-box">
      <p>{{ errorMessage }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <div v-else-if="result.content.length === 0" class="state-box">
      <p>{{ emptyMessage }}</p>
      <button v-if="hasFilter" type="button" class="btn btn-secondary" @click="clearFilters">
        조건 초기화
      </button>
      <button
        v-else-if="filters.tab === 'ongoing' || filters.tab === 'mine'"
        type="button"
        class="btn btn-primary"
        @click="filters.tab === 'mine' ? selectTab('ongoing') : goCreate()"
      >
        {{ filters.tab === 'mine' ? '진행 중인 챌린지 보기' : '챌린지 열기' }}
      </button>
    </div>

    <ul v-else class="card-grid">
      <li v-for="challenge in result.content" :key="challenge.challengeId">
        <ChallengeCard :challenge="challenge" />
      </li>
    </ul>

    <AppPagination
      v-if="result && !loading"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />
  </section>
</template>

<style scoped>
.challenge-page {
  max-width: 960px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head .btn {
  flex: none;
}

.tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 12px;
  overflow-x: auto;
}

.tab {
  flex: none;
  padding: 8px 14px;
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-sub);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 999px;
  cursor: pointer;
}

.tab.active {
  color: #fff;
  background: var(--color-primary);
  border-color: var(--color-primary);
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 16px;
  margin-bottom: 16px;
}

.category {
  display: flex;
  align-items: center;
  gap: 8px;
}

.category .input {
  width: auto;
  min-width: 160px;
}

.filter-label {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 12px;
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-sub);
  background: var(--color-surface-subtle);
  border: 1px solid transparent;
  border-radius: 999px;
  cursor: pointer;
}

.chip.active {
  color: var(--color-primary);
  background: var(--color-primary-soft);
  border-color: var(--color-primary-border);
}

.card-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.card-grid > li {
  display: flex;
}

.card-grid > li > :deep(.challenge-card) {
  flex: 1;
}

.card-skeleton {
  height: 168px;
}

@media (max-width: 720px) {
  .page-head {
    flex-direction: column;
  }

  .card-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .category,
  .category .input {
    width: 100%;
  }
}
</style>
