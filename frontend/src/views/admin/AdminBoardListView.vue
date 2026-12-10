<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { deleteBoardByAdmin, getAdminBoards, setBoardHidden } from '@/api/admin'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import AppModal from '@/components/common/AppModal.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { BOARD_TYPES } from '@/constants/board'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

const PAGE_SIZE = 20

const HIDDEN_FILTERS = [
  { value: undefined, label: '전체' },
  { value: 'true', label: '숨김' },
  { value: 'false', label: '공개' },
]

const route = useRoute()
const router = useRouter()

/* 조건은 URL 쿼리에 둔다 (새로고침 · 뒤로 가기 유지). 서버 조건(AdminBoardSearchCondition)에 있는 것만 쓴다. */
const filters = computed(() => ({
  hidden: ['true', 'false'].includes(route.query.hidden) ? route.query.hidden : undefined,
  boardType: BOARD_TYPES.some((t) => t.value === route.query.boardType)
    ? route.query.boardType
    : undefined,
  keyword: typeof route.query.keyword === 'string' ? route.query.keyword : undefined,
  page: /^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0,
}))

const keywordInput = ref('')
const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const actionError = ref('')
const actionMessage = ref('')
const processingId = ref(null)
const deleteTarget = ref(null)

const deleteOpen = computed({
  get: () => deleteTarget.value !== null,
  set: (value) => {
    if (!value && processingId.value === null) deleteTarget.value = null
  },
})

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getAdminBoards({ ...filters.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getAdminErrorMessage(error, '게시글을 불러오지 못했어요.')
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

function updateQuery(changes) {
  const next = { ...route.query, ...changes }
  Object.keys(next).forEach((key) => {
    if (next[key] === undefined || next[key] === '' || next[key] === null) delete next[key]
  })
  actionError.value = ''
  actionMessage.value = ''
  router.push({ query: next })
}

function search() {
  updateQuery({ keyword: keywordInput.value.trim() || undefined, page: undefined })
}

function changePage(page) {
  updateQuery({ page: page === 0 ? undefined : page })
  window.scrollTo({ top: 0 })
}

/** 숨김 · 해제는 되돌릴 수 있어 확인 없이 처리한다. 필터와 맞지 않게 된 행이 빠지도록 목록을 다시 받는다. */
async function toggleHidden(board) {
  actionError.value = ''
  actionMessage.value = ''
  processingId.value = board.boardId
  try {
    await setBoardHidden(board.boardId, !board.hidden)
    actionMessage.value = board.hidden
      ? `"${board.title}" 글을 다시 보이게 했어요.`
      : `"${board.title}" 글을 숨겼어요.`
    await load()
  } catch (error) {
    actionError.value = getAdminErrorMessage(error, '숨김 상태를 바꾸지 못했어요.')
  } finally {
    processingId.value = null
  }
}

async function removeBoard() {
  const board = deleteTarget.value
  if (!board) return
  actionError.value = ''
  actionMessage.value = ''
  processingId.value = board.boardId
  try {
    await deleteBoardByAdmin(board.boardId)
    actionMessage.value = `"${board.title}" 글을 삭제했어요.`
    // 마지막 페이지의 마지막 글을 지웠으면 앞 페이지로 간다.
    if (result.value.content.length === 1 && filters.value.page > 0) {
      updateQuery({ page: filters.value.page - 1 || undefined })
      actionMessage.value = `"${board.title}" 글을 삭제했어요.`
    } else {
      await load()
    }
  } catch (error) {
    actionError.value = getAdminErrorMessage(error, '게시글을 삭제하지 못했어요.')
  } finally {
    processingId.value = null
    deleteTarget.value = null
  }
}
</script>

<template>
  <section class="admin-page">
    <div class="page-head">
      <h1 class="page-title">게시글 관리</h1>
      <p class="page-desc">숨긴 글까지 모두 보여요. 숨긴 글은 여기서만 다시 보이게 할 수 있어요.</p>
    </div>

    <div class="toolbar">
      <div class="tabs" role="tablist" aria-label="숨김 여부">
        <button
          v-for="option in HIDDEN_FILTERS"
          :key="option.label"
          type="button"
          role="tab"
          class="tab"
          :class="{ active: filters.hidden === option.value }"
          :aria-selected="filters.hidden === option.value"
          @click="updateQuery({ hidden: option.value, page: undefined })"
        >
          {{ option.label }}
        </button>
      </div>

      <div class="search-row">
        <select
          class="input type-select"
          :value="filters.boardType ?? ''"
          aria-label="게시판 종류"
          @change="updateQuery({ boardType: $event.target.value || undefined, page: undefined })"
        >
          <option value="">게시판 전체</option>
          <option v-for="type in BOARD_TYPES" :key="type.value" :value="type.value">
            {{ type.label }}
          </option>
        </select>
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
    </div>

    <p v-if="actionMessage" class="alert alert-success" role="status">{{ actionMessage }}</p>
    <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>

    <div class="card list-card">
      <div v-if="loading && !result" class="state-box">게시글을 불러오는 중…</div>

      <div v-else-if="errorMessage" class="state-box">
        <p>{{ errorMessage }}</p>
        <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
      </div>

      <div v-else-if="result.content.length === 0" class="state-box">
        <p>조건에 맞는 게시글이 없어요.</p>
      </div>

      <div v-else class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th scope="col">제목</th>
              <th scope="col">작성자</th>
              <th scope="col">게시판</th>
              <th scope="col">작성일</th>
              <th scope="col">상태</th>
              <th scope="col"><span class="sr-only">관리</span></th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="board in result.content"
              :key="board.boardId"
              :class="{ 'is-hidden': board.hidden }"
            >
              <td class="title-cell">
                <!-- 숨긴 글은 일반 상세 화면이 404 라 링크를 걸지 않는다. -->
                <span v-if="board.hidden" class="title">{{ board.title }}</span>
                <RouterLink
                  v-else
                  :to="{ name: 'board-detail', params: { boardId: board.boardId } }"
                  class="title text-link"
                >
                  {{ board.title }}
                </RouterLink>
                <span v-if="board.commentCount > 0" class="comment-count"
                  >[{{ board.commentCount }}]</span
                >
              </td>
              <td>{{ board.writer.nickname }}</td>
              <td><BoardTypeBadge :type="board.boardType" /></td>
              <td class="date">{{ formatDateTime(board.createdAt) }}</td>
              <td>
                <span class="status" :class="board.hidden ? 'status-hidden' : 'status-public'">
                  {{ board.hidden ? '숨김' : '공개' }}
                </span>
              </td>
              <td class="actions">
                <button
                  type="button"
                  class="btn btn-secondary btn-sm"
                  :disabled="processingId !== null"
                  @click="toggleHidden(board)"
                >
                  {{ board.hidden ? '숨김 해제' : '숨기기' }}
                </button>
                <button
                  type="button"
                  class="btn btn-danger btn-sm"
                  :disabled="processingId !== null"
                  @click="deleteTarget = board"
                >
                  삭제
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AppModal v-model:open="deleteOpen" title="게시글 삭제 (관리자)">
      <p class="confirm-message">
        <strong>{{ deleteTarget?.title }}</strong
        ><br />
        이 글을 삭제할까요? 댓글도 함께 삭제되고 되돌릴 수 없어요.
      </p>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="processingId !== null"
          @click="deleteOpen = false"
        >
          취소
        </button>
        <button
          type="button"
          class="btn btn-danger"
          :disabled="processingId !== null"
          @click="removeBoard"
        >
          {{ processingId !== null ? '삭제 중…' : '삭제' }}
        </button>
      </template>
    </AppModal>
  </section>
</template>

<style scoped>
.admin-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-width: 1040px;
  margin: 0 auto;
}

.page-head .page-desc {
  margin-bottom: 0;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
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

.tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.search-row {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.type-select {
  width: auto;
}

.search {
  display: flex;
  gap: 6px;
}

.list-card {
  padding: 0;
  overflow: hidden;
}

.table-wrap {
  overflow-x: auto;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.table th,
.table td {
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border);
  text-align: left;
  vertical-align: middle;
  white-space: nowrap;
}

.table th {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 700;
}

.table tbody tr:last-child td {
  border-bottom: none;
}

.title-cell {
  max-width: 360px;
  white-space: normal;
}

.title {
  overflow-wrap: anywhere;
}

.is-hidden .title {
  color: var(--color-text-muted);
}

.comment-count {
  margin-left: 4px;
  color: var(--color-primary);
  font-size: 13px;
}

.date {
  color: var(--color-text-sub);
}

.status {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.status-public {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.status-hidden {
  background: var(--color-surface-subtle);
  color: var(--color-text-muted);
}

.actions {
  display: flex;
  gap: 6px;
  justify-content: flex-end;
}

.btn-sm {
  min-height: 34px;
  padding: 0 12px;
  font-size: 13.5px;
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>
