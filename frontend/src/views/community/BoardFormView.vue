<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { RouterLink, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { createBoard, getBoard, updateBoard } from '@/api/board'
import { getChallenge } from '@/api/challenge'
import AppModal from '@/components/common/AppModal.vue'
import MathContent from '@/components/common/MathContent.vue'
import MathToolbar from '@/components/common/MathToolbar.vue'
import { hasEmptySlot, useMathInsert } from '@/composables/useMathInsert'
import { BOARD_TYPES } from '@/constants/board'
import { useAuthStore } from '@/stores/auth'
import { completionShareDraft } from '@/utils/challenge'
import { getErrorMessage } from '@/utils/error'

const TITLE_MAX = 200
const CONTENT_MAX = 20000

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

/** /boards/new → 작성, /boards/:boardId/edit → 수정 */
const isEdit = computed(() => route.name === 'board-edit')

const form = reactive({ boardType: 'QUESTION', title: '', problemId: '', content: '' })
const errors = reactive({})
const initialSnapshot = ref('')
const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)
const submitError = ref('')
const showPreview = ref(false)
let saved = false

// 수식 툴바: 본문 textarea 에서 Tab / Shift+Tab 으로 빈칸(□)을 오간다.
const contentEl = ref(null)
const { onKeydown: onContentKeydown, focusNextSlot } = useMathInsert(contentEl)
// 채우지 않은 빈칸이 남은 채 제출하면 한 번 묻는다. (막지는 않는다)
const slotConfirmOpen = ref(false)

const snapshot = () => JSON.stringify(form)
// 폼이 실제로 보이고 초기값이 잡힌 경우에만 변경 여부를 본다. (로딩 중 · 불러오기 실패 화면에서는 확인창을 띄우지 않음)
const isDirty = computed(
  () =>
    initialSnapshot.value !== '' &&
    !loading.value &&
    !loadError.value &&
    snapshot() !== initialSnapshot.value,
)

/** 완주한 챌린지면 자유 게시판 초안을 채운다. 완주 전 · 없는 챌린지 · 오류면 빈 작성 화면 그대로 (T-FB5-2) */
async function fillChallengeDraft(challengeId) {
  try {
    const { data } = await getChallenge(challengeId)
    if (data.myParticipation?.status !== 'COMPLETED') return
    // 불러오는 사이에 직접 쓰기 시작했으면 덮어쓰지 않는다.
    if (form.title.trim() || form.content.trim()) return
    Object.assign(form, completionShareDraft(data, window.location.origin))
  } catch {
    // 초안은 덤이라 실패해도 작성은 그대로 할 수 있다.
  }
}

async function init() {
  loadError.value = ''
  initialSnapshot.value = ''
  if (!isEdit.value) {
    // 문제 화면 등에서 ?problemId= 로 들어오면 미리 채워 둔다.
    if (/^\d+$/.test(route.query.problemId ?? '')) form.problemId = route.query.problemId
    // 챌린지 상세의 [완주 인증하기]로 들어오면 (?fromChallenge=) 내가 완주한 챌린지일 때만 초안을 채운다 (§15-6).
    // 주소에는 챌린지 번호만 싣고 초안은 상세 API 로 다시 만든다 (새로고침해도 같은 초안, 개인 정보 없음).
    if (/^\d+$/.test(route.query.fromChallenge ?? ''))
      await fillChallengeDraft(route.query.fromChallenge)
    initialSnapshot.value = snapshot()
    return
  }

  loading.value = true
  try {
    const { data } = await getBoard(route.params.boardId)
    if (data.writer.memberId !== auth.memberId) {
      loadError.value = '본인이 작성한 게시글만 수정할 수 있어요.'
      return
    }
    Object.assign(form, {
      boardType: data.boardType,
      title: data.title,
      problemId: data.problem?.problemId ? String(data.problem.problemId) : '',
      content: data.content,
    })
    initialSnapshot.value = snapshot()
  } catch (error) {
    loadError.value = getErrorMessage(error, '게시글을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

// 작성 ↔ 수정 화면을 오갈 때만 다시 초기화한다. (저장 후 상세로 이동할 때는 실행하지 않음)
watch(
  () => [route.name, route.params.boardId],
  ([name]) => {
    if (name === 'board-new' || name === 'board-edit') init()
  },
  { immediate: true },
)

function validate() {
  Object.keys(errors).forEach((key) => delete errors[key])
  if (!form.title.trim()) errors.title = '제목을 입력해 주세요.'
  else if (form.title.trim().length > TITLE_MAX)
    errors.title = `제목은 ${TITLE_MAX}자 이하로 입력해 주세요.`
  if (!form.content.trim()) errors.content = '내용을 입력해 주세요.'
  else if (form.content.length > CONTENT_MAX)
    errors.content = `내용은 ${CONTENT_MAX.toLocaleString()}자 이하로 입력해 주세요.`
  if (form.problemId !== '' && !/^\d+$/.test(String(form.problemId).trim()))
    errors.problemId = '문제 번호는 숫자로 입력해 주세요.'
  return Object.keys(errors).length === 0
}

function submit() {
  submitError.value = ''
  if (!validate()) return
  if (hasEmptySlot(form.content)) {
    slotConfirmOpen.value = true
    return
  }
  save()
}

/** 빈칸 확인 창에서 "빈칸 채우기" → 창을 닫고 첫 빈칸으로 간다. */
function fillSlots() {
  slotConfirmOpen.value = false
  // 창이 닫히며 포커스를 되돌린 뒤에 빈칸을 선택한다.
  nextTick(focusNextSlot)
}

function saveAnyway() {
  slotConfirmOpen.value = false
  save()
}

async function save() {
  const payload = {
    boardType: form.boardType,
    title: form.title.trim(),
    content: form.content,
    problemId: form.problemId === '' ? null : Number(form.problemId),
  }

  submitting.value = true
  try {
    let boardId = route.params.boardId
    if (isEdit.value) {
      await updateBoard(boardId, payload)
    } else {
      const { data } = await createBoard(payload)
      boardId = data.boardId
    }
    saved = true
    router.replace({ name: 'board-detail', params: { boardId } })
  } catch (error) {
    submitError.value = getErrorMessage(error, '게시글을 저장하지 못했어요.')
  } finally {
    submitting.value = false
  }
}

function cancel() {
  if (isEdit.value) router.push({ name: 'board-detail', params: { boardId: route.params.boardId } })
  else router.push({ name: 'boards' })
}

// 작성 중인 내용이 있으면 페이지를 떠나기 전에 확인한다.
onBeforeRouteLeave(() => {
  if (saved || !isDirty.value) return true
  return window.confirm('작성 중인 내용이 사라져요. 페이지를 떠날까요?')
})
</script>

<template>
  <section class="form-page">
    <h1 class="page-title">{{ isEdit ? '게시글 수정' : '글쓰기' }}</h1>
    <p class="page-desc">
      수식은 <code>$x^2$</code> 처럼 $ 로, 한 줄 수식은 <code>$$...$$</code> 로 감싸 주세요. 아래
      버튼으로 수식을 넣고 Tab 으로 빈칸을 이동할 수 있어요.
    </p>

    <div v-if="loading" class="card state-box">게시글을 불러오는 중…</div>

    <div v-else-if="loadError" class="card state-box">
      <p>{{ loadError }}</p>
      <RouterLink :to="{ name: 'boards' }" class="text-link">목록으로</RouterLink>
    </div>

    <form v-else class="card form" novalidate @submit.prevent="submit">
      <div class="field">
        <span class="label">게시판<span class="required">*</span></span>
        <div class="type-options" role="radiogroup" aria-label="게시판 유형">
          <label
            v-for="type in BOARD_TYPES"
            :key="type.value"
            class="type-option"
            :class="{ active: form.boardType === type.value }"
          >
            <input v-model="form.boardType" type="radio" name="boardType" :value="type.value" />
            {{ type.label }}
          </label>
        </div>
      </div>

      <div class="field">
        <label for="title">제목<span class="required">*</span></label>
        <input
          id="title"
          v-model="form.title"
          class="input"
          :class="{ invalid: errors.title }"
          :maxlength="TITLE_MAX"
          placeholder="제목을 입력하세요"
        />
        <span v-if="errors.title" class="field-error">{{ errors.title }}</span>
      </div>

      <div class="field">
        <label for="problemId">문제 번호 (선택)</label>
        <input
          id="problemId"
          v-model="form.problemId"
          class="input problem-input"
          :class="{ invalid: errors.problemId }"
          inputmode="numeric"
          placeholder="예: 2"
        />
        <span v-if="errors.problemId" class="field-error">{{ errors.problemId }}</span>
        <span v-else class="hint"
          >질문하거나 풀이를 공유할 문제가 있다면 문제 번호를 적어 주세요. 글에 문제가 함께
          표시돼요.</span
        >
      </div>

      <div class="field">
        <div class="content-label">
          <label for="content">내용<span class="required">*</span></label>
          <button type="button" class="preview-toggle" @click="showPreview = !showPreview">
            {{ showPreview ? '미리보기 닫기' : '수식 미리보기' }}
          </button>
        </div>
        <MathToolbar target="content" class="content-toolbar" />
        <textarea
          id="content"
          ref="contentEl"
          v-model="form.content"
          class="input textarea"
          :class="{ invalid: errors.content }"
          rows="14"
          :maxlength="CONTENT_MAX"
          placeholder="내용을 입력하세요"
          @keydown="onContentKeydown"
        ></textarea>
        <span v-if="errors.content" class="field-error">{{ errors.content }}</span>
        <div v-if="showPreview" class="preview">
          <MathContent v-if="form.content.trim()" :content="form.content" />
          <p v-else class="hint">내용을 입력하면 여기에 미리보기가 보여요.</p>
        </div>
      </div>

      <p v-if="submitError" class="alert alert-error" role="alert">{{ submitError }}</p>

      <div class="actions">
        <button type="button" class="btn btn-secondary" @click="cancel">취소</button>
        <button type="submit" class="btn btn-primary" :disabled="submitting">
          {{ submitting ? '저장 중…' : isEdit ? '수정 완료' : '등록' }}
        </button>
      </div>
    </form>

    <AppModal v-model:open="slotConfirmOpen" title="빈칸 확인">
      <p class="confirm-message">채우지 않은 빈칸(□)이 있어요. 그대로 등록할까요?</p>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="fillSlots">빈칸 채우기</button>
        <button type="button" class="btn btn-primary" :disabled="submitting" @click="saveAnyway">
          그대로 등록
        </button>
      </template>
    </AppModal>
  </section>
</template>

<style scoped>
.form-page {
  max-width: 880px;
  margin: 0 auto;
}

.page-desc code {
  padding: 1px 4px;
  border-radius: 4px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  font-size: 13px;
}

.label {
  font-size: 14px;
  font-weight: 600;
}

.type-options {
  display: flex;
  gap: 8px;
}

.type-option {
  display: inline-flex;
  align-items: center;
  padding: 8px 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  font-weight: 600;
  cursor: pointer;
}

.type-option input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}

.type-option.active {
  border-color: var(--color-primary);
  background: #edf2ff;
  color: var(--color-primary);
}

.type-option:has(input:focus-visible) {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.problem-input {
  max-width: 200px;
}

.content-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.preview-toggle {
  border: none;
  background: none;
  color: var(--color-primary);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.content-toolbar {
  margin-bottom: -2px;
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
}

.textarea {
  height: auto;
  padding: 12px;
  resize: vertical;
  line-height: 1.7;
}

.preview {
  padding: 16px;
  border: 1px dashed var(--color-border);
  border-radius: var(--radius);
  background: var(--color-bg);
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
