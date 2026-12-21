<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { deleteBoardByAdmin, setBoardHidden } from '@/api/admin'
import { deleteBoard, getBoard } from '@/api/board'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import CommentSection from '@/components/board/CommentSection.vue'
import LikeButton from '@/components/board/LikeButton.vue'
import WriterLink from '@/components/board/WriterLink.vue'
import AppModal from '@/components/common/AppModal.vue'
import MathContent from '@/components/common/MathContent.vue'
import FollowButton from '@/components/member/FollowButton.vue'
import ReportModal from '@/components/report/ReportModal.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage, getErrorMessage } from '@/utils/error'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const board = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const notFound = ref(false)
// 삭제 · 숨김 요청 중 (버튼을 모두 막는다)
const processing = ref(false)
const actionError = ref('')

const isMine = computed(
  () => board.value && auth.memberId !== null && board.value.writer.memberId === auth.memberId,
)
// 관리자이고 남의 글이면 숨기기 · 관리자 삭제만 보여 준다. (관리자도 남의 글은 수정하지 않는다)
const showAdminActions = computed(() => !!board.value && auth.isAdmin && !isMine.value)
// 신고: 로그인한 일반 회원이 남의 글을 볼 때만. (관리자는 바로 숨길 수 있으므로 신고 버튼을 두지 않는다)
const canReport = computed(() => !!board.value && auth.isLoggedIn && !auth.isAdmin && !isMine.value)
const reportOpen = ref(false)

/**
 * 확인 모달에 띄울 작업. null 이면 닫힌 상태.
 * { title, message, confirmLabel, danger, run }
 */
const pending = ref(null)
const confirmOpen = computed({
  get: () => pending.value !== null,
  set: (value) => {
    if (!value && !processing.value) pending.value = null
  },
})

// 작성자 옆 팔로우 버튼: 로그인했고, 내 글이 아니고, 탈퇴한 작성자가 아닐 때만 보여 준다.
const canFollowWriter = computed(
  () => !!board.value && auth.isLoggedIn && !isMine.value && !board.value.writer.withdrawn,
)

const commentSection = ref(null)

function onWriterFollowChange(following) {
  board.value.writerFollowedByMe = following
  // 본문 작성자가 쓴 댓글의 팔로우 버튼도 같은 상태로 맞춘다.
  commentSection.value?.setWriterFollowed(board.value.writer.memberId, following)
}

/** 좋아요 버튼이 서버 값으로 알려 준 상태를 게시글에 반영한다. */
function onLikeChange({ liked, likeCount }) {
  board.value.likedByMe = liked
  board.value.likeCount = likeCount
}

function onCommentFollowChange({ memberId, following }) {
  if (memberId === board.value.writer.memberId) board.value.writerFollowedByMe = following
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

async function runPending() {
  const task = pending.value
  if (!task || processing.value) return
  actionError.value = ''
  processing.value = true
  try {
    await task.run()
  } catch (error) {
    actionError.value = task.errorMessage(error)
  } finally {
    processing.value = false
    pending.value = null
  }
}

function askRemove() {
  pending.value = {
    title: '게시글 삭제',
    message: '게시글을 삭제할까요? 댓글도 함께 삭제되고 되돌릴 수 없어요.',
    confirmLabel: '삭제',
    run: async () => {
      await deleteBoard(board.value.boardId)
      router.replace({ name: 'boards' })
    },
    errorMessage: (error) => getErrorMessage(error, '게시글을 삭제하지 못했어요.'),
  }
}

function askHide() {
  pending.value = {
    title: '게시글 숨기기',
    message:
      '이 글을 숨길까요? 숨긴 글은 목록과 상세에서 보이지 않고, 관리자 화면에서 다시 보이게 할 수 있어요.',
    confirmLabel: '숨기기',
    run: async () => {
      await setBoardHidden(board.value.boardId, true)
      // 숨긴 글은 상세 API 가 404 이므로 목록으로 보낸다. 목록이 history state 의 notice 를 띄운다.
      router.replace({ name: 'boards', state: { notice: '글을 숨겼어요.' } })
    },
    errorMessage: (error) => getAdminErrorMessage(error, '게시글을 숨기지 못했어요.'),
  }
}

function askAdminRemove() {
  pending.value = {
    title: '게시글 삭제 (관리자)',
    message: '이 글을 삭제할까요? 댓글도 함께 삭제되고 되돌릴 수 없어요.',
    confirmLabel: '삭제',
    run: async () => {
      await deleteBoardByAdmin(board.value.boardId)
      router.replace({ name: 'boards', state: { notice: '글을 삭제했어요.' } })
    },
    errorMessage: (error) => getAdminErrorMessage(error, '게시글을 삭제하지 못했어요.'),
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

        <MathContent :content="board.content" images class="post-body" />

        <div class="post-like">
          <LikeButton
            :board-id="board.boardId"
            :liked="board.likedByMe"
            :count="board.likeCount"
            @change="onLikeChange"
          />
        </div>

        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>

        <footer v-if="isMine" class="post-actions">
          <RouterLink
            :to="{ name: 'board-edit', params: { boardId: board.boardId } }"
            class="btn btn-secondary"
          >
            수정
          </RouterLink>
          <button type="button" class="btn btn-danger" :disabled="processing" @click="askRemove">
            삭제
          </button>
        </footer>
        <footer v-else-if="showAdminActions" class="post-actions">
          <span class="admin-label">관리자</span>
          <button type="button" class="btn btn-secondary" :disabled="processing" @click="askHide">
            숨기기
          </button>
          <button
            type="button"
            class="btn btn-danger"
            :disabled="processing"
            @click="askAdminRemove"
          >
            삭제(관리자)
          </button>
        </footer>
        <footer v-else-if="canReport" class="post-actions">
          <button type="button" class="btn btn-secondary" @click="reportOpen = true">신고</button>
        </footer>
      </article>

      <div class="card">
        <CommentSection
          ref="commentSection"
          :board-id="board.boardId"
          :initial-comments="board.comments"
          @follow-change="onCommentFollowChange"
        />
      </div>
    </template>

    <ReportModal
      v-if="board"
      v-model:open="reportOpen"
      target-type="BOARD"
      :target-id="board.boardId"
    />

    <AppModal v-model:open="confirmOpen" :title="pending?.title ?? ''">
      <p class="confirm-message">{{ pending?.message }}</p>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="processing"
          @click="confirmOpen = false"
        >
          취소
        </button>
        <button type="button" class="btn btn-danger" :disabled="processing" @click="runPending">
          {{ processing ? '처리 중…' : pending?.confirmLabel }}
        </button>
      </template>
    </AppModal>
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

.post-like {
  display: flex;
  justify-content: center;
  margin-top: 24px;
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

.admin-label {
  align-self: center;
  margin-right: auto;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text-muted);
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
}
</style>
