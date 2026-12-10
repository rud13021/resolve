<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { deleteBoard, getBoard } from '@/api/board'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import CommentSection from '@/components/board/CommentSection.vue'
import WriterLink from '@/components/board/WriterLink.vue'
import MathContent from '@/components/common/MathContent.vue'
import FollowButton from '@/components/member/FollowButton.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const board = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const notFound = ref(false)
const deleting = ref(false)
const actionError = ref('')

const isMine = computed(
  () => board.value && auth.memberId !== null && board.value.writer.memberId === auth.memberId,
)

// 작성자 옆 팔로우 버튼: 로그인했고, 내 글이 아니고, 탈퇴한 작성자가 아닐 때만 보여 준다.
const canFollowWriter = computed(
  () => !!board.value && auth.isLoggedIn && !isMine.value && !board.value.writer.withdrawn,
)

function onWriterFollowChange(following) {
  board.value.writerFollowedByMe = following
}

async function load() {
  loading.value = true
  errorMessage.value = ''
  notFound.value = false
  try {
    const { data } = await getBoard(route.params.boardId)
    board.value = data
  } catch (error) {
    board.value = null
    notFound.value = error.response?.status === 404
    errorMessage.value = getErrorMessage(error, '게시글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(() => route.params.boardId, load, { immediate: true })

async function remove() {
  if (!window.confirm('게시글을 삭제할까요? 댓글도 함께 삭제돼요.')) return
  actionError.value = ''
  deleting.value = true
  try {
    await deleteBoard(board.value.boardId)
    router.replace({ name: 'boards' })
  } catch (error) {
    actionError.value = getErrorMessage(error, '게시글을 삭제하지 못했어요.')
    deleting.value = false
  }
}

function goBack() {
  // 목록에서 들어왔으면 뒤로 가기(검색 조건 유지), 아니면 목록으로
  if (window.history.state?.back) router.back()
  else router.push({ name: 'boards' })
}
</script>

<template>
  <section class="detail-page">
    <button type="button" class="back-link" @click="goBack">← 목록으로</button>

    <div v-if="loading" class="card state-box">게시글을 불러오는 중…</div>

    <div v-else-if="!board" class="card state-box">
      <p>{{ notFound ? '삭제되었거나 존재하지 않는 게시글이에요.' : errorMessage }}</p>
      <button v-if="!notFound" type="button" class="btn btn-secondary" @click="load">
        다시 시도
      </button>
      <RouterLink v-else :to="{ name: 'boards' }" class="text-link">목록으로</RouterLink>
    </div>

    <template v-else>
      <article class="card post">
        <header class="post-head">
          <div class="title-row">
            <BoardTypeBadge :type="board.boardType" />
            <h1 class="post-title">{{ board.title }}</h1>
          </div>
          <div class="meta">
            <span class="writer-row">
              <WriterLink :writer="board.writer" />
              <FollowButton
                v-if="canFollowWriter"
                :member-id="board.writer.memberId"
                :following="board.writerFollowedByMe"
                size="sm"
                @change="onWriterFollowChange"
                @error="actionError = $event"
              />
            </span>
            <span>{{ formatDateTime(board.createdAt) }}</span>
            <span v-if="board.updatedAt !== board.createdAt">(수정됨)</span>
            <span>조회 {{ board.viewCount }}</span>
          </div>
        </header>

        <!-- 태그된 문제 -->
        <section v-if="board.problem" class="problem">
          <div class="problem-head">
            <span class="problem-label">문제 #{{ board.problem.problemId }}</span>
            <span class="chips">
              <span class="chip">{{ board.problem.school }} {{ board.problem.grade }}</span>
              <span class="chip">{{ board.problem.category }}</span>
              <span class="chip">{{ board.problem.problemType }}</span>
              <span class="chip">난이도 {{ board.problem.difficulty }}</span>
              <span v-if="board.problem.conceptName" class="chip">
                {{ board.problem.conceptName }}
              </span>
            </span>
          </div>
          <MathContent :content="board.problem.questionText" mode="html" class="problem-body" />
          <RouterLink
            :to="{ name: 'boards', query: { problemId: board.problem.problemId } }"
            class="text-link problem-more"
          >
            이 문제의 다른 글 보기 →
          </RouterLink>
        </section>

        <MathContent :content="board.content" class="post-body" />

        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>

        <footer v-if="isMine" class="post-actions">
          <RouterLink
            :to="{ name: 'board-edit', params: { boardId: board.boardId } }"
            class="btn btn-secondary"
          >
            수정
          </RouterLink>
          <button type="button" class="btn btn-danger" :disabled="deleting" @click="remove">
            {{ deleting ? '삭제 중…' : '삭제' }}
          </button>
        </footer>
      </article>

      <div class="card">
        <CommentSection :board-id="board.boardId" :initial-comments="board.comments" />
      </div>
    </template>
  </section>
</template>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 880px;
  margin: 0 auto;
}

.back-link {
  align-self: flex-start;
  padding: 0;
  border: none;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  cursor: pointer;
}

.post-head {
  padding-bottom: 16px;
  border-bottom: 1px solid var(--color-border);
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.post-title {
  margin: 0;
  font-size: 22px;
  overflow-wrap: anywhere;
}

.writer-row {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.writer-row :deep(.follow-btn) {
  min-height: 30px;
  height: 30px;
  min-width: 72px;
  font-size: 13px;
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 10px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.problem {
  margin-top: 20px;
  padding: 16px 18px;
  border: 1px solid var(--color-border);
  border-left: 4px solid var(--color-primary);
  border-radius: var(--radius);
  background: var(--color-bg);
}

.problem-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.problem-label {
  font-weight: 700;
  color: var(--color-primary);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.chip {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  font-size: 12px;
  color: var(--color-text-sub);
}

.problem-body {
  font-size: 15px;
}

.problem-more {
  display: inline-block;
  margin-top: 8px;
  font-size: 14px;
}

.post-body {
  margin-top: 20px;
  min-height: 80px;
}

.alert {
  margin-top: 16px;
}

.post-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}
</style>
