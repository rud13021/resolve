<script setup>
import { computed, nextTick, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { deleteCommentByAdmin, setCommentHidden } from '@/api/admin'
import { createComment, deleteComment, getComments, updateComment } from '@/api/board'
import { MAX_COMMENT_IMAGES, countImages } from '@/api/communityImage'
import AppModal from '@/components/common/AppModal.vue'
import MathContent from '@/components/common/MathContent.vue'
import MathToolbar from '@/components/common/MathToolbar.vue'
import { useImageTokens } from '@/composables/useImageTokens'
import { useImageUpload } from '@/composables/useImageUpload'
import { hasEmptySlot, useMathInsert } from '@/composables/useMathInsert'
import ImageAttachButton from '@/components/board/ImageAttachButton.vue'
import WriterLink from '@/components/board/WriterLink.vue'
import FollowButton from '@/components/member/FollowButton.vue'
import ReportModal from '@/components/report/ReportModal.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage, getErrorMessage } from '@/utils/error'
import { imageMarkup } from '@/utils/imageTokens'

const MAX_LENGTH = 1000

/**
 * 게시글 상세의 댓글 목록 · 작성 · 수정 · 삭제. 댓글 수가 바뀌면 count 이벤트를 보낸다.
 * 댓글 작성자를 팔로우 · 취소하면 follow-change({ memberId, following }) 를 보낸다. (본문 작성자 버튼과 맞추기 위해)
 */
const props = defineProps({
  boardId: { type: Number, required: true },
  initialComments: { type: Array, default: () => [] },
})
const emit = defineEmits(['count', 'follow-change'])

const auth = useAuthStore()
const route = useRoute()

const comments = ref([...props.initialComments])
const newContent = ref('')
const submitting = ref(false)
const errorMessage = ref('')

const editingId = ref(null)
const editContent = ref('')
const savingId = ref(null)

// 수식 툴바: 새 댓글 · 댓글 수정 textarea 에서 Tab / Shift+Tab 으로 빈칸(□)을 오간다.
const newTextarea = ref(null)
const editTextarea = ref(null)
const newMath = useMathInsert(newTextarea)
const editMath = useMathInsert(editTextarea)
// v-for 안의 수정 textarea 는 한 번에 하나만 보이므로 함수 ref 로 그 요소만 잡는다.
const setEditTextarea = (element) => {
  editTextarea.value = element
}

// 이미지: 댓글에도 버튼 · 붙여넣기 · 끌어 놓기로 넣는다. (댓글당 MAX_COMMENT_IMAGES 장)
// 입력칸에는 이미지 표기를 ![사진 N] 으로 짧게 보여 주고, 미리보기 · 장수 · 글자 수 · 등록에는 펼친 글을 쓴다.
const newTokens = useImageTokens()
const editTokens = useImageTokens()
const newFull = computed(() => newTokens.expand(newContent.value))
const editFull = computed(() => editTokens.expand(editContent.value))
// textarea 의 글자 수 제한도 펼친 길이 기준이다.
const newMaxLength = computed(() => MAX_LENGTH - (newFull.value.length - newContent.value.length))
const editMaxLength = computed(
  () => MAX_LENGTH - (editFull.value.length - editContent.value.length),
)
/** 업로드가 끝나면 넣을 토큰. 펼친 길이가 제한을 넘으면 null (넣지 않고 안내) */
const tokenFor = (tokens, short, full) => (url) => {
  const markup = imageMarkup(url)
  if (full.value.length + markup.length + 2 > MAX_LENGTH) return null
  return tokens.add(markup, short.value)
}
const newImages = useImageUpload(newTextarea, {
  max: MAX_COMMENT_IMAGES,
  content: () => newFull.value,
  toText: tokenFor(newTokens, newContent, newFull),
})
const editImages = useImageUpload(editTextarea, {
  max: MAX_COMMENT_IMAGES,
  content: () => editFull.value,
  toText: tokenFor(editTokens, editContent, editFull),
})
const IMAGE_BUSY_MESSAGE = '사진을 올리는 중이에요. 다 올라간 뒤에 등록해 주세요.'
/** 수식이나 사진이 있으면 미리보기를 보여 준다. */
const needsPreview = (text) => text.includes('$') || countImages(text) > 0

// 채우지 않은 빈칸이 남은 채 등록 · 저장하면 한 번 묻는다. (막지는 않는다) 확인하면 pendingSlotAction 을 실행한다.
const pendingSlotAction = ref(null)
const slotConfirmOpen = computed({
  get: () => pendingSlotAction.value !== null,
  set: (value) => {
    if (!value) pendingSlotAction.value = null
  },
})

function confirmSlots(content, action, math) {
  if (!hasEmptySlot(content)) return action()
  pendingSlotAction.value = { action, math }
}

function fillSlots() {
  const { math } = pendingSlotAction.value
  pendingSlotAction.value = null
  // 창이 닫히며 포커스를 되돌린 뒤에 빈칸을 선택한다.
  nextTick(math.focusNextSlot)
}

function saveAnyway() {
  const { action } = pendingSlotAction.value
  pendingSlotAction.value = null
  action()
}

const isMine = (comment) => auth.memberId !== null && comment.writer.memberId === auth.memberId
// 작성자 옆 팔로우 버튼: 로그인했고, 내 댓글이 아니고, 탈퇴한 작성자가 아닐 때만
const canFollow = (comment) => auth.isLoggedIn && !isMine(comment) && !comment.writer.withdrawn

/** 같은 회원이 쓴 댓글이 여러 개면 버튼 상태를 함께 바꾼다. (본문 작성자 버튼이 바뀔 때도 부른다) */
function setWriterFollowed(memberId, following) {
  for (const comment of comments.value) {
    if (comment.writer.memberId === memberId) comment.writerFollowedByMe = following
  }
}

function onFollowChange(comment, following) {
  setWriterFollowed(comment.writer.memberId, following)
  emit('follow-change', { memberId: comment.writer.memberId, following })
}

defineExpose({ setWriterFollowed })

// 관리자이고 남의 댓글이면 숨기기 / 숨김 해제 · 삭제를 보여 준다. (본인 댓글은 일반 수정 · 삭제)
const canModerate = (comment) => auth.isAdmin && !isMine(comment)
// 신고: 로그인한 일반 회원이 남의 보이는 댓글에만. (숨긴 댓글은 이미 관리자가 처리했다)
const canReport = (comment) =>
  auth.isLoggedIn && !auth.isAdmin && !isMine(comment) && !comment.hidden
const reportTargetId = ref(null)
const reportOpen = computed({
  get: () => reportTargetId.value !== null,
  set: (value) => {
    if (!value) reportTargetId.value = null
  },
})

// 관리자 삭제 확인 모달에 띄울 댓글
const deleteTarget = ref(null)
const deleteOpen = computed({
  get: () => deleteTarget.value !== null,
  set: (value) => {
    if (!value && savingId.value === null) deleteTarget.value = null
  },
})

/** 숨김 · 해제는 되돌릴 수 있어 확인 없이 처리한다. 숨김 문구 · 원래 내용은 서버가 주므로 목록을 다시 받는다. */
async function toggleHidden(comment) {
  errorMessage.value = ''
  savingId.value = comment.commentId
  try {
    await setCommentHidden(comment.commentId, !comment.hidden)
    const { data } = await getComments(props.boardId)
    comments.value = data
    emit('count', comments.value.length)
  } catch (error) {
    errorMessage.value = getAdminErrorMessage(
      error,
      comment.hidden ? '댓글 숨김을 해제하지 못했어요.' : '댓글을 숨기지 못했어요.',
    )
  } finally {
    savingId.value = null
  }
}

async function removeByAdmin() {
  const comment = deleteTarget.value
  if (!comment) return
  errorMessage.value = ''
  savingId.value = comment.commentId
  try {
    await deleteCommentByAdmin(comment.commentId)
    comments.value = comments.value.filter((c) => c.commentId !== comment.commentId)
    emit('count', comments.value.length)
  } catch (error) {
    errorMessage.value = getAdminErrorMessage(error, '댓글을 삭제하지 못했어요.')
  } finally {
    savingId.value = null
    deleteTarget.value = null
  }
}

function submit() {
  errorMessage.value = ''
  if (newImages.busy) {
    errorMessage.value = IMAGE_BUSY_MESSAGE
    return
  }
  const content = newFull.value.trim()
  if (!content) {
    errorMessage.value = '댓글 내용을 입력해 주세요.'
    return
  }
  confirmSlots(content, () => postComment(content), newMath)
}

async function postComment(content) {
  submitting.value = true
  try {
    const { data } = await createComment(props.boardId, content)
    comments.value.push(data)
    newContent.value = ''
    newTokens.reset()
    newImages.reset()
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
  editContent.value = editTokens.fold(comment.content)
}

function cancelEdit() {
  editingId.value = null
  editContent.value = ''
  editTokens.reset()
  editImages.reset()
}

function saveEdit(comment) {
  errorMessage.value = ''
  if (editImages.busy) {
    errorMessage.value = IMAGE_BUSY_MESSAGE
    return
  }
  const content = editFull.value.trim()
  if (!content) {
    errorMessage.value = '댓글 내용을 입력해 주세요.'
    return
  }
  confirmSlots(content, () => putComment(comment, content), editMath)
}

async function putComment(comment, content) {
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
      <li
        v-for="comment in comments"
        :key="comment.commentId"
        class="comment"
        :class="{ 'is-hidden': comment.hidden }"
      >
        <div class="comment-head">
          <WriterLink :writer="comment.writer" />
          <FollowButton
            v-if="canFollow(comment)"
            :member-id="comment.writer.memberId"
            :following="comment.writerFollowedByMe"
            size="sm"
            class="comment-follow"
            @change="onFollowChange(comment, $event)"
            @error="errorMessage = $event"
          />
          <span class="date">
            {{ formatDateTime(comment.createdAt) }}
            <template v-if="comment.updatedAt !== comment.createdAt"> (수정됨)</template>
          </span>
          <span v-if="isMine(comment) && editingId !== comment.commentId" class="comment-actions">
            <!-- 숨긴 댓글은 내용이 안내 문구로 내려와서, 수정하면 원래 내용 대신 그 문구로 덮어쓰게 된다. -->
            <button
              v-if="!comment.hidden"
              type="button"
              class="link-btn"
              @click="startEdit(comment)"
            >
              수정
            </button>
            <button
              type="button"
              class="link-btn danger"
              :disabled="savingId === comment.commentId"
              @click="remove(comment)"
            >
              삭제
            </button>
          </span>
          <span v-else-if="canModerate(comment)" class="comment-actions">
            <button
              type="button"
              class="link-btn"
              :disabled="savingId === comment.commentId"
              @click="toggleHidden(comment)"
            >
              {{ comment.hidden ? '숨김 해제' : '숨기기' }}
            </button>
            <button
              type="button"
              class="link-btn danger"
              :disabled="savingId === comment.commentId"
              @click="deleteTarget = comment"
            >
              삭제
            </button>
          </span>
          <span v-else-if="canReport(comment)" class="comment-actions">
            <button type="button" class="link-btn" @click="reportTargetId = comment.commentId">
              신고
            </button>
          </span>
        </div>

        <form
          v-if="editingId === comment.commentId"
          class="edit-form"
          @submit.prevent="saveEdit(comment)"
        >
          <MathToolbar :target="editTextarea" compact />
          <textarea
            :ref="setEditTextarea"
            v-model="editContent"
            class="input textarea"
            rows="3"
            :maxlength="editMaxLength"
            aria-label="댓글 수정"
            :class="{ dragging: editImages.dragging }"
            @keydown="editMath.onKeydown"
            @paste="editImages.onPaste"
            @dragover="editImages.onDragOver"
            @dragleave="editImages.onDragLeave"
            @drop="editImages.onDrop"
          ></textarea>
          <ImageAttachButton :uploader="editImages" compact />
          <div v-if="needsPreview(editFull)" class="mini-preview" aria-label="미리보기">
            <MathContent :content="editFull" images />
          </div>
          <div class="form-actions">
            <button type="button" class="btn btn-secondary btn-sm" @click="cancelEdit">취소</button>
            <button
              type="submit"
              class="btn btn-primary btn-sm"
              :disabled="savingId === comment.commentId || editImages.busy"
            >
              저장
            </button>
          </div>
        </form>
        <MathContent v-else :content="comment.content" images class="comment-body" />
      </li>
    </ul>

    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <form v-if="auth.isLoggedIn" class="write-form" @submit.prevent="submit">
      <MathToolbar :target="newTextarea" compact />
      <textarea
        ref="newTextarea"
        v-model="newContent"
        class="input textarea"
        rows="3"
        :maxlength="newMaxLength"
        placeholder="댓글을 입력하세요. 수식은 $x^2$ 처럼 $ 로 감싸면 돼요."
        aria-label="댓글 작성"
        :class="{ dragging: newImages.dragging }"
        @keydown="newMath.onKeydown"
        @paste="newImages.onPaste"
        @dragover="newImages.onDragOver"
        @dragleave="newImages.onDragLeave"
        @drop="newImages.onDrop"
      ></textarea>
      <ImageAttachButton :uploader="newImages" compact />
      <div v-if="needsPreview(newFull)" class="mini-preview" aria-label="미리보기">
        <MathContent :content="newFull" images />
      </div>
      <div class="form-actions">
        <span class="length">{{ newFull.length }} / {{ MAX_LENGTH }}</span>
        <button
          type="submit"
          class="btn btn-primary btn-sm"
          :disabled="submitting || newImages.busy"
        >
          {{ submitting ? '등록 중…' : newImages.busy ? '사진 올리는 중…' : '댓글 등록' }}
        </button>
      </div>
    </form>
    <p v-else class="login-note">
      <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="text-link">
        로그인
      </RouterLink>
      하고 댓글을 남겨 보세요.
    </p>

    <AppModal v-model:open="slotConfirmOpen" title="빈칸 확인">
      <p class="confirm-message">채우지 않은 빈칸(□)이 있어요. 그대로 등록할까요?</p>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="fillSlots">빈칸 채우기</button>
        <button type="button" class="btn btn-primary" @click="saveAnyway">그대로 등록</button>
      </template>
    </AppModal>

    <AppModal v-model:open="deleteOpen" title="댓글 삭제 (관리자)">
      <p class="confirm-message">이 댓글을 삭제할까요? 되돌릴 수 없어요.</p>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="savingId !== null"
          @click="deleteOpen = false"
        >
          취소
        </button>
        <button
          type="button"
          class="btn btn-danger"
          :disabled="savingId !== null"
          @click="removeByAdmin"
        >
          {{ savingId !== null ? '삭제 중…' : '삭제' }}
        </button>
      </template>
    </AppModal>
    <ReportModal v-model:open="reportOpen" target-type="COMMENT" :target-id="reportTargetId" />
  </section>
</template>

<style scoped>
.confirm-message {
  margin: 0;
  line-height: 1.6;
}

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

.comment.is-hidden .comment-body {
  color: var(--color-text-muted);
  font-style: italic;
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

.comment-head .comment-follow {
  min-height: 26px;
  height: 26px;
  min-width: 64px;
  padding: 0 10px;
  font-size: 12px;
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

.write-form,
.edit-form {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.mini-preview {
  padding: 8px 12px;
  border: 1px dashed var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-bg);
  font-size: 14px;
}

.textarea {
  height: auto;
  padding: 10px 12px;
  resize: vertical;
  line-height: 1.6;
}

.textarea.dragging {
  border-color: var(--color-primary);
  outline: 2px dashed var(--color-primary);
  outline-offset: -4px;
  background: var(--color-primary-soft);
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 2px;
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
