<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getMyBoards } from '@/api/member'
import AppPagination from '@/components/common/AppPagination.vue'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import { BOARD_TYPES } from '@/constants/board'
import { formatRelative } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

/**
 * 내가 쓴 글 (GET /api/members/me/boards). 관리자가 숨긴 글도 나오고 hidden 으로 표시된다.
 * 숨긴 글은 상세가 404 라 링크를 걸지 않는다.
 * 게시판 종류 · 페이지는 URL 쿼리(boardType · boardPage)에 둔다 → 상세에 갔다가 뒤로 와도 같은 목록이 보인다.
 */
const PAGE_SIZE = 10
// 첫 불러오기가 끝나면(성공 · 실패) 알린다. 내 활동 탭이 목록 위치로 스크롤을 다시 맞출 때 쓴다.
const emit = defineEmits(['settled'])

const route = useRoute()
const router = useRouter()

const boardType = computed(() =>
  BOARD_TYPES.some((t) => t.value === route.query.boardType) ? route.query.boardType : '',
)
const page = computed(() =>
  /^\d+$/.test(route.query.boardPage ?? '') ? Number(route.query.boardPage) : 0,
)

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getMyBoards({
      boardType: boardType.value || undefined,
      page: page.value,
      size: PAGE_SIZE,
    })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '내가 쓴 글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch([boardType, page], load)
load().then(() => emit('settled'))

function updateQuery(changes) {
  const query = { ...route.query, ...changes }
  for (const key of Object.keys(changes)) {
    if (query[key] === '' || query[key] === 0 || query[key] == null) delete query[key]
  }
  router.replace({ query })
}

function changeType(event) {
  updateQuery({ boardType: event.target.value, boardPage: 0 })
}

function changePage(next) {
  updateQuery({ boardPage: next })
}
</script>

<template>
  <div class="card list-card">
    <div class="card-head">
      <h2 class="section-title">
        내가 쓴 글
        <span v-if="result" class="count">{{ result.totalElements }}</span>
      </h2>
      <label class="type-filter">
        <span class="sr-only">게시판 종류</span>
        <select class="input" aria-label="게시판 종류" :value="boardType" @change="changeType">
          <option value="">전체 게시판</option>
          <option v-for="type in BOARD_TYPES" :key="type.value" :value="type.value">
            {{ type.label }}
          </option>
        </select>
      </label>
    </div>

    <p v-if="loading && !result" class="state-text" role="status">내가 쓴 글을 불러오는 중…</p>

    <div v-else-if="errorMessage" class="state-row" role="alert">
      <p>{{ errorMessage }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <p v-else-if="result && result.content.length === 0" class="state-text">
      <template v-if="boardType">이 게시판에 쓴 글이 없어요.</template>
      <template v-else>
        아직 쓴 글이 없어요.
        <RouterLink :to="{ name: 'board-new' }" class="text-link">첫 글 쓰기</RouterLink>
      </template>
    </p>

    <ul v-else-if="result" class="board-list" :aria-busy="loading">
      <li v-for="board in result.content" :key="board.boardId" class="board-item">
        <component
          :is="board.hidden ? 'div' : RouterLink"
          v-bind="
            board.hidden ? {} : { to: { name: 'board-detail', params: { boardId: board.boardId } } }
          "
          class="board-row"
          :class="{ hidden: board.hidden }"
        >
          <span class="title-row">
            <BoardTypeBadge :type="board.boardType" />
            <span class="title">{{ board.title }}</span>
            <span v-if="board.commentCount > 0" class="comment-count">
              [{{ board.commentCount }}]
            </span>
            <span v-if="board.likeCount > 0" class="like-count">
              <span aria-hidden="true">♥</span>
              <span class="sr-only">좋아요</span>
              {{ board.likeCount }}
            </span>
          </span>
          <span class="meta">
            <span v-if="board.hidden" class="hidden-badge">관리자가 숨긴 글</span>
            <span>{{ formatRelative(board.createdAt) }}</span>
            <span>조회 {{ board.viewCount }}</span>
            <span v-if="board.problemId" class="problem-tag">문제 #{{ board.problemId }}</span>
          </span>
        </component>
      </li>
    </ul>

    <p v-if="result?.content.some((b) => b.hidden)" class="hidden-note">
      관리자가 숨긴 글은 다른 회원에게 보이지 않고, 열어 볼 수 없어요.
    </p>

    <AppPagination
      v-if="result"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />
  </div>
</template>

<style scoped>
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.section-title {
  margin: 0;
  font-size: 17px;
}

.count {
  margin-left: 4px;
  color: var(--color-primary);
}

.type-filter .input {
  width: auto;
  min-width: 130px;
  padding-top: 6px;
  padding-bottom: 6px;
  font-size: 14px;
}

.state-text {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row p {
  margin: 0;
}

.board-list {
  margin: 0 -8px;
  padding: 0;
  list-style: none;
}

.board-item + .board-item {
  border-top: 1px solid var(--color-border);
}

.board-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px 8px;
  border-radius: var(--radius-sm);
}

a.board-row:hover {
  background: var(--color-bg);
}

.board-row.hidden .title {
  color: var(--color-text-sub);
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

.like-count {
  flex-shrink: 0;
  color: var(--color-danger);
  font-size: 13px;
  font-weight: 700;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.hidden-badge {
  padding: 0 6px;
  border-radius: 4px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-weight: 700;
}

.problem-tag {
  color: var(--color-primary);
}

.hidden-note {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--color-text-muted);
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
