<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getMyComments } from '@/api/member'
import AppPagination from '@/components/common/AppPagination.vue'
import { formatRelative } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import { IMAGE_MARKUP } from '@/utils/imageTokens'

/**
 * 내가 쓴 댓글 (GET /api/members/me/comments).
 * 항목: { commentId, content, hidden, createdAt, boardId, boardTitle, boardHidden }
 * 숨긴 댓글은 서버가 원문 대신 안내 문구를 내려 준다. 원글이 숨겨졌으면 boardId · boardTitle 이 없어 링크를 걸지 않는다.
 * 페이지는 URL 쿼리(commentPage)에 둔다.
 */
const PAGE_SIZE = 10
// 첫 불러오기가 끝나면(성공 · 실패) 알린다. 내 활동 탭이 목록 위치로 스크롤을 다시 맞출 때 쓴다.
const emit = defineEmits(['settled'])
const EXCERPT_LENGTH = 80

const route = useRoute()
const router = useRouter()

const page = computed(() =>
  /^\d+$/.test(route.query.commentPage ?? '') ? Number(route.query.commentPage) : 0,
)

const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getMyComments({ page: page.value, size: PAGE_SIZE })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '내가 쓴 댓글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(page, load)
load().then(() => emit('settled'))

function changePage(next) {
  const query = { ...route.query, commentPage: next }
  if (next === 0) delete query.commentPage
  router.replace({ query })
}

/** 댓글 앞부분: 본문 이미지 표기는 [사진] 으로 줄이고 줄바꿈을 한 칸으로. (이모지가 잘리지 않게 글자 단위로 자른다) */
function excerpt(content) {
  const text = (content ?? '').replace(IMAGE_MARKUP, '[사진]').replace(/\s+/g, ' ').trim()
  const chars = Array.from(text)
  return chars.length > EXCERPT_LENGTH ? `${chars.slice(0, EXCERPT_LENGTH).join('')}…` : text
}
</script>

<template>
  <div class="card">
    <div class="card-head">
      <h2 class="section-title">
        내가 쓴 댓글
        <span v-if="result" class="count">{{ result.totalElements }}</span>
      </h2>
    </div>

    <p v-if="loading && !result" class="state-text" role="status">내가 쓴 댓글을 불러오는 중…</p>

    <div v-else-if="errorMessage" class="state-row" role="alert">
      <p>{{ errorMessage }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <p v-else-if="result && result.content.length === 0" class="state-text">
      아직 쓴 댓글이 없어요.
    </p>

    <ul v-else-if="result" class="comment-list" :aria-busy="loading">
      <li v-for="comment in result.content" :key="comment.commentId" class="comment-item">
        <p class="content" :class="{ hidden: comment.hidden }">
          <span v-if="comment.hidden" class="hidden-badge">숨김</span>
          {{ excerpt(comment.content) }}
        </p>
        <p class="meta">
          <RouterLink
            v-if="!comment.boardHidden && comment.boardId"
            :to="{ name: 'board-detail', params: { boardId: comment.boardId } }"
            class="board-link"
          >
            {{ comment.boardTitle }}
          </RouterLink>
          <span v-else class="board-hidden">관리자가 숨긴 글에 단 댓글</span>
          <span>{{ formatRelative(comment.createdAt) }}</span>
        </p>
      </li>
    </ul>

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

.comment-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.comment-item {
  padding: 12px 0;
}

.comment-item + .comment-item {
  border-top: 1px solid var(--color-border);
}

.content {
  margin: 0 0 6px;
  font-size: 14px;
  word-break: break-word;
}

.content.hidden {
  color: var(--color-text-sub);
}

.hidden-badge {
  margin-right: 4px;
  padding: 0 6px;
  border-radius: 4px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 12px;
  font-weight: 700;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.board-link {
  overflow: hidden;
  max-width: 100%;
  color: var(--color-primary);
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.board-link:hover {
  text-decoration: underline;
}

.board-hidden {
  color: var(--color-text-muted);
}
</style>
