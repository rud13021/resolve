<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import {
  deleteBoardByAdmin,
  deleteCommentByAdmin,
  getAdminBoard,
  getAdminBoards,
  setBoardHidden,
  setBoardNotice,
  setCommentHidden,
} from '@/api/admin'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminDetailDrawer from '@/components/admin/AdminDetailDrawer.vue'
import AdminFilterBar from '@/components/admin/AdminFilterBar.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import MathContent from '@/components/common/MathContent.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { BOARD_TYPES } from '@/constants/board'
import { useToastStore } from '@/stores/toast'
import { formatDate, formatDateTime } from '@/utils/date'
import { getAdminErrorMessage } from '@/utils/error'

/**
 * 커뮤니티 관리: 숨긴 글까지 모든 글 목록. 오른쪽 상세 패널에서 본문 · 댓글 미리보기,
 * 글 숨김 / 공지 고정 / 삭제, 댓글 숨김 / 삭제. 숨김 · 공지는 되돌릴 수 있어 확인 없이 처리하고, 삭제만 확인한다.
 */
const PAGE_SIZE = 20

const toast = useToastStore()
const { page, detailId, pick, digits, route, updateQuery, changePage, openDetail, closeDetail } =
  useAdminQuery()

const SELECTS = [
  {
    key: 'hidden',
    label: '공개 상태',
    options: [
      { value: 'false', label: '공개' },
      { value: 'true', label: '숨김' },
    ],
  },
  { key: 'boardType', label: '게시판', options: BOARD_TYPES },
]

const COLUMNS = [
  { key: 'boardId', label: 'ID', width: '72px', nowrap: true },
  { key: 'title', label: '제목' },
  { key: 'writer', label: '작성자', nowrap: true },
  { key: 'boardType', label: '게시판', nowrap: true },
  { key: 'viewCount', label: '조회', align: 'right', nowrap: true },
  { key: 'createdAt', label: '작성일', nowrap: true },
  { key: 'hidden', label: '상태', nowrap: true },
]

const filters = computed(() => ({
  hidden: pick('hidden', ['true', 'false']),
  boardType: pick(
    'boardType',
    BOARD_TYPES.map((t) => t.value),
  ),
  memberId: digits(route.query.memberId) ?? undefined,
  keyword: pick('keyword'),
  page: page.value,
}))

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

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

watch(filters, load, { immediate: true, deep: true })

/* ───── 상세 패널 ───── */
const detail = ref(null)
const detailLoading = ref(false)
const detailError = ref('')

async function loadDetail(id) {
  detailLoading.value = true
  detailError.value = ''
  try {
    const { data } = await getAdminBoard(id)
    if (detailId.value === id) detail.value = data
  } catch (error) {
    detail.value = null
    detailError.value = getAdminErrorMessage(error, '게시글을 불러오지 못했어요.')
  } finally {
    detailLoading.value = false
  }
}

watch(
  detailId,
  (id) => {
    detail.value = null
    if (id !== null) loadDetail(id)
  },
  { immediate: true },
)

const drawerOpen = computed({
  get: () => detailId.value !== null,
  set: (value) => {
    if (!value) closeDetail()
  },
})

/* ───── 글 · 댓글 조치 ───── */
const busy = ref(false)

/** 조치 하나를 실행하고 상세 · 목록을 다시 받는다. 오류는 서버 메시지를 토스트로 */
async function run(action, successMessage, fallback) {
  busy.value = true
  try {
    await action()
    toast.success(successMessage)
    await Promise.all([detailId.value !== null ? loadDetail(detailId.value) : null, load()])
    return true
  } catch (error) {
    toast.error(getAdminErrorMessage(error, fallback))
    return false
  } finally {
    busy.value = false
  }
}

const toggleBoardHidden = () =>
  run(
    () => setBoardHidden(detail.value.boardId, !detail.value.hidden),
    detail.value.hidden ? '글을 다시 공개했어요.' : '글을 숨겼어요.',
    '숨김 상태를 바꾸지 못했어요.',
  )

const toggleNotice = () =>
  run(
    () => setBoardNotice(detail.value.boardId, !detail.value.notice),
    detail.value.notice ? '공지 고정을 해제했어요.' : '공지로 고정했어요.',
    '공지 상태를 바꾸지 못했어요.',
  )

const toggleCommentHidden = (comment) =>
  run(
    () => setCommentHidden(comment.commentId, !comment.hidden),
    comment.hidden ? '댓글을 다시 공개했어요.' : '댓글을 숨겼어요.',
    '댓글 숨김 상태를 바꾸지 못했어요.',
  )

// 삭제 확인: { type: 'board' | 'comment', target }
const deleteTarget = ref(null)
const deleteOpen = computed({
  get: () => deleteTarget.value !== null,
  set: (value) => {
    if (!value) deleteTarget.value = null
  },
})

async function confirmDelete() {
  const { type, target } = deleteTarget.value
  if (type === 'board') {
    busy.value = true
    try {
      await deleteBoardByAdmin(target.boardId)
      toast.success('글을 삭제했어요.')
      deleteTarget.value = null
      await closeDetail()
      // 마지막 페이지의 마지막 글을 지웠으면 앞 페이지로 간다.
      if (result.value?.content.length === 1 && page.value > 0) {
        updateQuery({ page: page.value - 1 || undefined })
      } else {
        await load()
      }
    } catch (error) {
      toast.error(getAdminErrorMessage(error, '게시글을 삭제하지 못했어요.'))
      deleteTarget.value = null
    } finally {
      busy.value = false
    }
    return
  }
  await run(
    () => deleteCommentByAdmin(target.commentId),
    '댓글을 삭제했어요.',
    '댓글을 삭제하지 못했어요.',
  )
  deleteTarget.value = null
}

const memberFilter = computed(() => filters.value.memberId)
</script>

<template>
  <section class="admin-list-page">
    <div class="list-head">
      <AdminFilterBar :selects="SELECTS" placeholder="제목 · 내용 검색">
        <RouterLink :to="{ name: 'admin-notice-new' }" class="btn btn-primary btn-sm">
          공지 작성
        </RouterLink>
      </AdminFilterBar>
    </div>
    <div class="list-sub">
      <span v-if="memberFilter" class="member-chip">
        회원 #{{ memberFilter }} 의 글만 보는 중
        <button
          type="button"
          class="chip-clear"
          aria-label="회원 조건 지우기"
          @click="updateQuery({ memberId: undefined, page: undefined })"
        >
          ✕
        </button>
      </span>
      <span class="total">
        {{ result ? `총 ${result.totalElements.toLocaleString()}개 · 숨긴 글 포함, 최신순` : '' }}
      </span>
    </div>

    <AdminTable
      :columns="COLUMNS"
      :rows="result?.content ?? []"
      row-key="boardId"
      :loading="loading"
      :error="errorMessage"
      empty-text="조건에 맞는 게시글이 없어요."
      :selected-key="detailId"
      :row-class="(row) => ({ 'is-hidden': row.hidden })"
      @row-click="(row) => openDetail(row.boardId)"
      @retry="load"
    >
      <template #cell-title="{ row }">
        <span class="title-cell">
          <AdminStatusBadge v-if="row.notice" label="공지" tone="primary" />
          <span class="title">{{ row.title }}</span>
          <span v-if="row.commentCount > 0" class="comment-count">[{{ row.commentCount }}]</span>
        </span>
      </template>
      <template #cell-writer="{ row }">{{ row.writer.nickname }}</template>
      <template #cell-boardType="{ row }"><BoardTypeBadge :type="row.boardType" /></template>
      <template #cell-viewCount="{ row }">{{ row.viewCount.toLocaleString() }}</template>
      <template #cell-createdAt="{ row }">
        <span class="date">{{ formatDate(row.createdAt) }}</span>
      </template>
      <template #cell-hidden="{ row }">
        <AdminStatusBadge
          :label="row.hidden ? '숨김' : '공개'"
          :tone="row.hidden ? 'muted' : 'success'"
        />
      </template>
    </AdminTable>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />

    <AdminDetailDrawer v-model:open="drawerOpen" title="게시글 상세">
      <div v-if="detailLoading && !detail" class="drawer-state">불러오는 중…</div>
      <div v-else-if="detailError" class="drawer-state">
        <p>{{ detailError }}</p>
        <button type="button" class="btn btn-secondary" @click="loadDetail(detailId)">
          다시 시도
        </button>
      </div>
      <template v-else-if="detail">
        <div class="post-badges">
          <BoardTypeBadge :type="detail.boardType" />
          <AdminStatusBadge v-if="detail.notice" label="공지" tone="primary" />
          <AdminStatusBadge
            :label="detail.hidden ? '숨김' : '공개'"
            :tone="detail.hidden ? 'muted' : 'success'"
          />
        </div>
        <h3 class="post-title">{{ detail.title }}</h3>
        <p class="post-meta">
          <RouterLink
            v-if="!detail.writer.withdrawn"
            :to="{ name: 'admin-members', query: { detail: detail.writer.memberId } }"
            class="text-link"
          >
            {{ detail.writer.nickname }}
          </RouterLink>
          <span v-else>{{ detail.writer.nickname }}</span>
          · {{ formatDateTime(detail.createdAt) }} · 조회 {{ detail.viewCount.toLocaleString() }}
          <template v-if="detail.problemId"> · 문제 #{{ detail.problemId }}</template>
        </p>
        <p v-if="detail.hidden" class="alert alert-info hidden-note">
          숨긴 글이에요. 일반 화면에서는 보이지 않고, 글에 넣은 사진도 미리보기에 나오지 않아요.
        </p>

        <div class="post-body">
          <MathContent :content="detail.content" images />
        </div>

        <section class="comments" aria-label="댓글">
          <h4>댓글 {{ detail.comments.length }}</h4>
          <p v-if="detail.comments.length === 0" class="empty">댓글이 없어요.</p>
          <ul v-else class="comment-list">
            <li
              v-for="comment in detail.comments"
              :key="comment.commentId"
              class="comment"
              :class="{ 'is-hidden': comment.hidden }"
            >
              <div class="comment-head">
                <strong>{{ comment.writer.nickname }}</strong>
                <span class="date">{{ formatDateTime(comment.createdAt) }}</span>
                <AdminStatusBadge v-if="comment.hidden" label="숨김" tone="muted" />
              </div>
              <MathContent :content="comment.content" images class="comment-body" />
              <div class="comment-actions">
                <button
                  type="button"
                  class="btn btn-secondary btn-xs"
                  :disabled="busy"
                  @click="toggleCommentHidden(comment)"
                >
                  {{ comment.hidden ? '숨김 해제' : '숨기기' }}
                </button>
                <button
                  type="button"
                  class="btn btn-danger btn-xs"
                  :disabled="busy"
                  @click="deleteTarget = { type: 'comment', target: comment }"
                >
                  삭제
                </button>
              </div>
            </li>
          </ul>
        </section>
      </template>

      <template v-if="detail" #footer>
        <RouterLink
          v-if="!detail.hidden"
          :to="{ name: 'board-detail', params: { boardId: detail.boardId } }"
          class="btn btn-secondary footer-left"
          target="_blank"
        >
          일반 화면에서 보기 ↗
        </RouterLink>
        <button type="button" class="btn btn-secondary" :disabled="busy" @click="toggleNotice">
          {{ detail.notice ? '공지 해제' : '공지 고정' }}
        </button>
        <button type="button" class="btn btn-secondary" :disabled="busy" @click="toggleBoardHidden">
          {{ detail.hidden ? '숨김 해제' : '숨기기' }}
        </button>
        <button
          type="button"
          class="btn btn-danger"
          :disabled="busy"
          @click="deleteTarget = { type: 'board', target: detail }"
        >
          삭제
        </button>
      </template>
    </AdminDetailDrawer>

    <AdminConfirmModal
      v-model:open="deleteOpen"
      :title="deleteTarget?.type === 'board' ? '게시글 삭제' : '댓글 삭제'"
      confirm-label="삭제"
      danger
      :busy="busy"
      @confirm="confirmDelete"
    >
      <p v-if="deleteTarget?.type === 'board'" class="confirm-text">
        <strong>{{ deleteTarget.target.title }}</strong
        ><br />
        이 글을 삭제할까요? 댓글도 함께 삭제되고 되돌릴 수 없어요. 되돌릴 수 있게 하려면 숨기기를
        쓰세요.
      </p>
      <p v-else class="confirm-text">
        이 댓글을 삭제할까요? 되돌릴 수 없어요. 되돌릴 수 있게 하려면 숨기기를 쓰세요.
      </p>
    </AdminConfirmModal>
  </section>
</template>

<style scoped>
.admin-list-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1400px;
}

.list-sub {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 20px;
}

.total {
  margin-left: auto;
  color: var(--color-text-sub);
  font-size: 13.5px;
}

.member-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px 4px 12px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 600;
}

.chip-clear {
  width: 22px;
  height: 22px;
  border: none;
  border-radius: 50%;
  background: none;
  color: inherit;
  cursor: pointer;
}

.chip-clear:hover {
  background: var(--color-primary-border);
}

.title-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.title {
  overflow-wrap: anywhere;
}

:deep(.is-hidden) .title {
  color: var(--color-text-muted);
}

.comment-count {
  color: var(--color-primary);
  font-size: 13px;
}

.date {
  color: var(--color-text-sub);
  font-size: 13px;
}

.btn-sm {
  min-height: 40px;
  padding: 0 14px;
  font-size: 14px;
}

.btn-xs {
  min-height: 30px;
  padding: 0 10px;
  font-size: 12.5px;
}

.drawer-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 40px 0;
  color: var(--color-text-sub);
  text-align: center;
}

.post-badges {
  display: flex;
  gap: 6px;
  margin-bottom: 8px;
}

.post-title {
  margin: 0 0 4px;
  font-size: 18px;
  overflow-wrap: anywhere;
}

.post-meta {
  margin: 0 0 12px;
  color: var(--color-text-sub);
  font-size: 13px;
}

.hidden-note {
  margin: 0 0 12px;
  font-size: 13px;
}

.post-body {
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
  overflow-wrap: anywhere;
}

.comments {
  margin-top: 20px;
}

.comments h4 {
  margin: 0 0 8px;
  font-size: 14px;
}

.empty {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 13.5px;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.comment {
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
}

.comment.is-hidden {
  background: var(--color-surface-subtle);
}

.comment.is-hidden .comment-body {
  color: var(--color-text-sub);
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.comment-body {
  margin-top: 4px;
  font-size: 14px;
  overflow-wrap: anywhere;
}

.comment-actions {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
  margin-top: 6px;
}

.footer-left {
  margin-right: auto;
}

.confirm-text {
  margin: 0;
}
</style>
