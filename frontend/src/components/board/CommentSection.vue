<script setup>
import { ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { createComment, deleteComment, updateComment } from '@/api/board'
import MathContent from '@/components/common/MathContent.vue'
import WriterLink from '@/components/board/WriterLink.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const MAX_LENGTH = 1000

/** 게시글 상세의 댓글 목록 · 작성 · 수정 · 삭제. 댓글 수가 바뀌면 count 이벤트를 보낸다. */
const props = defineProps({
  boardId: { type: Number, required: true },
  initialComments: { type: Array, default: () => [] },
})
const emit = defineEmits(['count'])

const auth = useAuthStore()
const route = useRoute()

const comments = ref([...props.initialComments])
const newContent = ref('')
const submitting = ref(false)
const errorMessage = ref('')

const editingId = ref(null)
const editContent = ref('')
const savingId = ref(null)

const isMine = (comment) => auth.memberId !== null && comment.writer.memberId === auth.memberId

async function submit() {
  errorMessage.value = ''
  const content = newContent.value.trim()
  if (!content) {
    errorMessage.value = '댓글 내용을 입력해 주세요.'
    return
  }
  submitting.value = true
  try {
    const { data } = await createComment(props.boardId, content)
    comments.value.push(data)
    newContent.value = ''
    emit('count', comments.value.length)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '댓글을 등록하지 못했어요.')
  } finally {
    submitting.value = false
  }
}

function startEdit(comment) {
  errorMessage.value = ''
  editingId.value = comment.commentId
  editContent.value = comment.content
}

function cancelEdit() {
  editingId.value = null
  editContent.value = ''
}

async function saveEdit(comment) {
  errorMessage.value = ''
  const content = editContent.value.trim()
  if (!content) {
    errorMessage.value = '댓글 내용을 입력해 주세요.'
    return
  }
  savingId.value = comment.commentId
  try {
    const { data } = await updateComment(comment.commentId, content)
    Object.assign(comment, data)
    cancelEdit()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '댓글을 수정하지 못했어요.')
  } finally {
    savingId.value = null
  }
}

async function remove(comment) {
  if (!window.confirm('댓글을 삭제할까요?')) return
  errorMessage.value = ''
  savingId.value = comment.commentId
  try {
    await deleteComment(comment.commentId)
    comments.value = comments.value.filter((c) => c.commentId !== comment.commentId)
    emit('count', comments.value.length)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '댓글을 삭제하지 못했어요.')
  } finally {
    savingId.value = null
  }
}
</script>

<template>
  <section class="comments">
    <h2 class="comments-title">댓글 {{ comments.length }}</h2>

    <p v-if="comments.length === 0" class="empty">첫 댓글을 남겨 보세요.</p>

    <ul v-else class="comment-list">
      <li v-for="comment in comments" :key="comment.commentId" class="comment">
        <div class="comment-head">
          <WriterLink :writer="comment.writer" />
          <span class="date">
            {{ formatDateTime(comment.createdAt) }}
            <template v-if="comment.updatedAt !== comment.createdAt"> (수정됨)</template>
          </span>
          <span v-if="isMine(comment) && editingId !== comment.commentId" class="comment-actions">
            <button type="button" class="link-btn" @click="startEdit(comment)">수정</button>
            <button
              type="button"
              class="link-btn danger"
              :disabled="savingId === comment.commentId"
              @click="remove(comment)"
            >
              삭제
            </button>
          </span>
        </div>

        <form
          v-if="editingId === comment.commentId"
          class="edit-form"
          @submit.prevent="saveEdit(comment)"
        >
          <textarea
            v-model="editContent"
            class="input textarea"
            rows="3"
            :maxlength="MAX_LENGTH"
            aria-label="댓글 수정"
          ></textarea>
          <div class="form-actions">
            <button type="button" class="btn btn-secondary btn-sm" @click="cancelEdit">취소</button>
            <button
              type="submit"
              class="btn btn-primary btn-sm"
              :disabled="savingId === comment.commentId"
            >
              저장
            </button>
          </div>
        </form>
        <MathContent v-else :content="comment.content" class="comment-body" />
      </li>
    </ul>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <form v-if="auth.isLoggedIn" class="write-form" @submit.prevent="submit">
      <textarea
        v-model="newContent"
        class="input textarea"
        rows="3"
        :maxlength="MAX_LENGTH"
        placeholder="댓글을 입력하세요. 수식은 $x^2$ 처럼 $ 로 감싸면 돼요."
        aria-label="댓글 작성"
      ></textarea>
      <div class="form-actions">
        <span class="length">{{ newContent.length }} / {{ MAX_LENGTH }}</span>
        <button type="submit" class="btn btn-primary btn-sm" :disabled="submitting">
          {{ submitting ? '등록 중…' : '댓글 등록' }}
        </button>
      </div>
    </form>
    <p v-else class="login-note">
      <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="text-link">
        로그인
      </RouterLink>
      하고 댓글을 남겨 보세요.
    </p>
  </section>
</template>

<style scoped>
.comments-title {
  font-size: 17px;
  margin-bottom: 12px;
}

.empty {
  margin: 0 0 16px;
  color: var(--color-text-sub);
}

.comment-list {
  margin: 0 0 16px;
  padding: 0;
  list-style: none;
}

.comment {
  padding: 14px 0;
}

.comment + .comment {
  border-top: 1px solid var(--color-border);
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
  font-size: 14px;
}

.date {
  color: var(--color-text-sub);
  font-size: 13px;
}

.comment-actions {
  margin-left: auto;
  display: flex;
  gap: 8px;
}

.link-btn {
  border: none;
  background: none;
  padding: 0;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

.link-btn:hover {
  color: var(--color-text);
}

.link-btn.danger:hover {
  color: var(--color-danger);
}

.textarea {
  height: auto;
  padding: 10px 12px;
  resize: vertical;
  line-height: 1.6;
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}

.length {
  margin-right: auto;
  font-size: 13px;
  color: var(--color-text-sub);
}

.btn-sm {
  height: 34px;
  padding: 0 14px;
  font-size: 14px;
}

.alert {
  margin-bottom: 12px;
}

.login-note {
  margin: 0;
  padding: 16px;
  border-radius: var(--radius);
  background: var(--color-bg);
  text-align: center;
  color: var(--color-text-sub);
}
</style>
