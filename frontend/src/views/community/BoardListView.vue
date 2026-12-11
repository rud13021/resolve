<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getBoards } from '@/api/board'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { BOARD_TYPES } from '@/constants/board'
import { useAuthStore } from '@/stores/auth'
import { formatRelative } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const PAGE_SIZE = 20

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

/* 검색 조건은 URL 쿼리에 둔다 → 새로고침 · 뒤로 가기 해도 같은 목록이 보인다. */
const filters = computed(() => ({
  boardType: BOARD_TYPES.some((t) => t.value === route.query.boardType)
    ? route.query.boardType
    : undefined,
  keyword: typeof route.query.keyword === 'string' ? route.query.keyword : undefined,
  problemId: /^\d+$/.test(route.query.problemId ?? '') ? Number(route.query.problemId) : undefined,
  // 팔로잉 피드는 로그인했을 때만 (비로그인으로 주소에 남아 있으면 무시해 401 을 피한다)
  following: route.query.following === 'true' && auth.isLoggedIn ? true : undefined,
  page: /^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0,
}))

const keywordInput = ref('')

// 상세 화면에서 관리자가 글을 숨기거나 삭제하고 넘어오면 history state 로 안내 문구를 받는다.
// 새로고침했을 때 다시 뜨지 않도록 읽은 뒤 state 에서 지운다.
const notice = ref(window.history.state?.notice ?? '')
if (notice.value) {
  window.history.replaceState({ ...window.history.state, notice: undefined }, '')
}
const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getBoards({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '게시글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(
  filters,
  (value) => {
    keywordInput.value = value.keyword ?? ''
    load()
  },
  { immediate: true },
)

/** 조건을 바꾸면 첫 페이지부터 다시 본다. */
function updateQuery(changes) {
  const next = { ...route.query, ...changes }
  Object.keys(next).forEach((key) => {
    if (next[key] === undefined || next[key] === '' || next[key] === null) delete next[key]
  })
  router.push({ query: next })
}

function selectType(type) {
  updateQuery({ boardType: type, page: undefined })
}

function search() {
  updateQuery({ keyword: keywordInput.value.trim() || undefined, page: undefined })
}

function toggleFollowing() {
  updateQuery({ following: filters.value.following ? undefined : 'true', page: undefined })
}

function clearFilters() {
  router.push({ query: {} })
}

function changePage(page) {
  updateQuery({ page: page === 0 ? undefined : page })
  window.scrollTo({ top: 0 })
}

function goWrite() {
  const query = filters.value.problemId ? { problemId: filters.value.problemId } : {}
  if (!auth.isLoggedIn) {
    router.push({
      name: 'login',
      query: { redirect: router.resolve({ name: 'board-new', query }).fullPath },
    })
    return
  }
  router.push({ name: 'board-new', query })
}

const hasFilter = computed(
  () =>
    !!(
      filters.value.boardType ||
      filters.value.keyword ||
      filters.value.problemId ||
      filters.value.following
    ),
)
</script>

<template>
  <section class="board-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">커뮤니티</h1>
        <p class="page-desc">모르는 문제를 묻고, 내 풀이를 나누고, 함께 공부해요.</p>
      </div>
      <button type="button" class="btn btn-primary" @click="goWrite">글쓰기</button>
    </div>

    <div class="toolbar">
      <div class="tabs" role="tablist">
        <button
          type="button"
          role="tab"
          class="tab"
          :class="{ active: !filters.boardType }"
          :aria-selected="!filters.boardType"
          @click="selectType(undefined)"
        >
          전체
        </button>
        <button
          v-for="type in BOARD_TYPES"
          :key="type.value"
          type="button"
          role="tab"
          class="tab"
          :class="{ active: filters.boardType === type.value }"
          :aria-selected="filters.boardType === type.value"
          @click="selectType(type.value)"
        >
          {{ type.label }}
        </button>
        <!-- 팔로잉 피드: 게시판 유형 · 검색과 함께 쓸 수 있도록 따로 켜고 끈다. -->
        <button
          v-if="auth.isLoggedIn"
          type="button"
          class="tab tab-following"
          :class="{ active: filters.following }"
          :aria-pressed="!!filters.following"
          @click="toggleFollowing"
        >
          팔로잉
        </button>
      </div>

      <form class="search" role="search" @submit.prevent="search">
        <input
          v-model="keywordInput"
          class="input"
          type="search"
          placeholder="제목 · 내용 검색"
          aria-label="게시글 검색"
        />
        <button type="submit" class="btn btn-secondary">검색</button>
      </form>
    </div>

    <p v-if="filters.problemId" class="filter-note">
      문제 #{{ filters.problemId }} 에 대한 글만 보고 있어요.
      <button
        type="button"
        class="link-btn"
        @click="updateQuery({ problemId: undefined, page: undefined })"
      >
        전체 보기
      </button>
    </p>

    <p v-if="notice" class="alert alert-success notice" role="status">{{ notice }}</p>

    <div class="card list-card">
      <div v-if="loading" class="state-box">게시글을 불러오는 중…</div>

      <div v-else-if="errorMessage" class="state-box">
        <p>{{ errorMessage }}</p>
        <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
      </div>

      <div v-else-if="result.content.length === 0" class="state-box">
        <template v-if="filters.following && !filters.keyword && !filters.boardType">
          <p>팔로우한 회원의 글이 없어요.</p>
          <RouterLink :to="{ name: 'my-follows' }" class="text-link">내 팔로우 보기</RouterLink>
        </template>
        <template v-else-if="hasFilter">
          <p>조건에 맞는 게시글이 없어요.</p>
          <button type="button" class="btn btn-secondary" @click="clearFilters">조건 초기화</button>
        </template>
        <template v-else>
          <p>아직 게시글이 없어요. 첫 글을 남겨 보세요!</p>
          <button type="button" class="btn btn-primary" @click="goWrite">글쓰기</button>
        </template>
      </div>

      <ul v-else class="board-list">
        <li v-for="board in result.content" :key="board.boardId" class="board-item">
          <RouterLink
            :to="{ name: 'board-detail', params: { boardId: board.boardId } }"
            class="board-link"
          >
            <span class="title-row">
              <BoardTypeBadge :type="board.boardType" />
              <span class="title">{{ board.title }}</span>
              <span v-if="board.commentCount > 0" class="comment-count">
                [{{ board.commentCount }}]
              </span>
            </span>
            <span class="meta">
              <span>{{ board.writer.nickname }}</span>
              <span>{{ formatRelative(board.createdAt) }}</span>
              <span>조회 {{ board.viewCount }}</span>
              <span v-if="board.problemId" class="problem-tag">문제 #{{ board.problemId }}</span>
            </span>
          </RouterLink>
        </li>
      </ul>
    </div>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />
  </section>
</template>

<style scoped>
.notice {
  margin-bottom: 12px;
}

.board-page {
  max-width: 880px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.tabs {
  display: flex;
  gap: 4px;
}

.tab {
  padding: 8px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.tab-following {
  margin-left: 8px;
}

.tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.search {
  display: flex;
  gap: 6px;
}

.search .input {
  width: 240px;
}

.filter-note {
  margin: 0 0 12px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.link-btn {
  border: none;
  background: none;
  color: var(--color-primary);
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.list-card {
  padding: 0;
}

.board-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.board-item + .board-item {
  border-top: 1px solid var(--color-border);
}

.board-link {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 20px;
}

.board-link:hover {
  background: var(--color-bg);
}

.title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.title {
  overflow: hidden;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.comment-count {
  flex-shrink: 0;
  color: var(--color-primary);
  font-size: 14px;
  font-weight: 700;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.problem-tag {
  color: var(--color-primary);
}

@media (max-width: 600px) {
  .search,
  .search .input {
    width: 100%;
  }
}
</style>
