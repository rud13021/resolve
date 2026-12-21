<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { createNotice } from '@/api/admin'
import { createBoard, getBoard, updateBoard } from '@/api/board'
import { getChallenge } from '@/api/challenge'
import { MAX_BOARD_IMAGES, communityImageSrc } from '@/api/communityImage'
import BoardTypeBadge from '@/components/board/BoardTypeBadge.vue'
import ImageAttachButton from '@/components/board/ImageAttachButton.vue'
import AppModal from '@/components/common/AppModal.vue'
import MathContent from '@/components/common/MathContent.vue'
import MathToolbar from '@/components/common/MathToolbar.vue'
import { useImageTokens } from '@/composables/useImageTokens'
import { useImageUpload } from '@/composables/useImageUpload'
import { hasEmptySlot, useMathInsert } from '@/composables/useMathInsert'
import { BOARD_TYPES } from '@/constants/board'
import { useAuthStore } from '@/stores/auth'
import { completionShareDraft } from '@/utils/challenge'
import { getErrorMessage } from '@/utils/error'
import { imageMarkup } from '@/utils/imageTokens'

const TITLE_MAX = 200
const CONTENT_MAX = 20000

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

/** /boards/new → 작성, /boards/:boardId/edit → 수정, /admin/boards/notice/new → 관리자 공지 작성 */
const isEdit = computed(() => route.name === 'board-edit')
// 공지 작성은 관리자 화면 안에서 같은 폼을 쓰고, 저장만 공지 API 로 보낸다. (공지로 고정된 글이 된다)
const isNotice = computed(() => route.name === 'admin-notice-new')

const form = reactive({
  boardType: isNotice.value ? 'FREE' : 'QUESTION',
  title: '',
  problemId: '',
  content: '',
})
const errors = reactive({})
const initialSnapshot = ref('')
const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)
const submitError = ref('')
let saved = false

// 수식 툴바: 본문 textarea 에서 Tab / Shift+Tab 으로 빈칸(□)을 오간다.
const contentEl = ref(null)
const { onKeydown: onContentKeydown, focusNextSlot } = useMathInsert(contentEl)
// 채우지 않은 빈칸이 남은 채 제출하면 한 번 묻는다. (막지는 않는다)
const slotConfirmOpen = ref(false)
// 이미지: 버튼 · 붙여넣기 · 끌어 놓기로 올리고 커서 자리에 ![사진](…) 을 넣는다.
// 작성 칸에는 이미지 표기를 ![사진 N] 으로 짧게 보여 준다. form.content 는 짧은 글이고,
// 미리보기 · 장수 · 글자 수 · 빈칸 확인 · 등록에는 펼친 긴 글(fullContent)을 쓴다.
const contentTokens = useImageTokens()
const fullContent = computed(() => contentTokens.expand(form.content))
// textarea 의 글자 수 제한도 펼친 길이 기준이다. (토큰이 펼쳐지며 늘어나는 만큼 줄인다)
const contentMaxLength = computed(
  () => CONTENT_MAX - (fullContent.value.length - form.content.length),
)
// 업로드가 끝나면 토큰을 넣는다. 펼친 길이가 제한을 넘으면 넣지 않는다. (줄바꿈 2자 여유)
function imageTokenFor(url) {
  const markup = imageMarkup(url)
  if (fullContent.value.length + markup.length + 2 > CONTENT_MAX) return null
  return contentTokens.add(markup, form.content)
}
const contentImages = useImageUpload(contentEl, {
  max: MAX_BOARD_IMAGES,
  content: () => fullContent.value,
  toText: imageTokenFor,
})
const IMAGE_BUSY_MESSAGE = '사진을 올리는 중이에요. 다 올라간 뒤에 등록해 주세요.'
// 작성 칸 아래 썸네일: 작성 칸 글의 ![사진 N] 토큰 (같은 이미지는 처음 나온 자리 하나만)
const contentThumbs = computed(() => contentTokens.find(form.content))
const failedThumbs = reactive(new Set())
// 썸네일을 누르면 입력칸에서 그 토큰을 선택한다 (지우거나 옮기기 쉽게).
function selectThumb(thumb) {
  const el = contentEl.value
  if (!el) return
  el.focus()
  el.setSelectionRange(thumb.start, thumb.end)
  // 선택한 줄이 보이게 스크롤한다.
  const lineHeight = parseFloat(getComputedStyle(el).lineHeight) || 24
  const line = el.value.slice(0, thumb.start).split('\n').length - 1
  el.scrollTop = Math.max(0, line * lineHeight - el.clientHeight / 3)
}

// 오른쪽 미리보기 (좁은 화면에서는 작성 / 미리보기 탭)
const PREVIEW_DELAY = 200
const activeTab = ref('write')
// 본문은 KaTeX 렌더가 무거우니 입력이 잠깐 멈췄을 때만 미리보기에 반영한다.
const previewContent = ref('')
let previewTimer = null
watch(
  fullContent,
  (value) => {
    clearTimeout(previewTimer)
    // 비었을 때(초기화 · 전부 지움)는 바로 반영한다.
    if (!value) previewContent.value = value
    else previewTimer = setTimeout(() => (previewContent.value = value), PREVIEW_DELAY)
  },
  { immediate: true },
)
onBeforeUnmount(() => clearTimeout(previewTimer))
const previewProblemId = computed(() => {
  const id = String(form.problemId).trim()
  return /^\d+$/.test(id) ? id : ''
})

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
      content: contentTokens.fold(data.content),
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
    if (name === 'board-new' || name === 'board-edit' || name === 'admin-notice-new') init()
  },
  { immediate: true },
)

function validate() {
  Object.keys(errors).forEach((key) => delete errors[key])
  if (!form.title.trim()) errors.title = '제목을 입력해 주세요.'
  else if (form.title.trim().length > TITLE_MAX)
    errors.title = `제목은 ${TITLE_MAX}자 이하로 입력해 주세요.`
  if (!form.content.trim()) errors.content = '내용을 입력해 주세요.'
  else if (fullContent.value.length > CONTENT_MAX)
    errors.content = `내용은 ${CONTENT_MAX.toLocaleString()}자 이하로 입력해 주세요.`
  if (form.problemId !== '' && !/^\d+$/.test(String(form.problemId).trim()))
    errors.problemId = '문제 번호는 숫자로 입력해 주세요.'
  return Object.keys(errors).length === 0
}

function submit() {
  submitError.value = ''
  if (contentImages.busy) {
    submitError.value = IMAGE_BUSY_MESSAGE
    return
  }
  if (!validate()) {
    // 좁은 화면에서 미리보기 탭을 보다가 등록하면 오류가 보이도록 작성 탭으로 돌아간다.
    activeTab.value = 'write'
    return
  }
  if (hasEmptySlot(fullContent.value)) {
    slotConfirmOpen.value = true
    return
  }
  save()
}

/** 빈칸 확인 창에서 "빈칸 채우기" → 창을 닫고 첫 빈칸으로 간다. */
function fillSlots() {
  slotConfirmOpen.value = false
  activeTab.value = 'write'
  // 창이 닫히며 포커스를 되돌린 뒤에 빈칸을 선택한다.
  nextTick(focusNextSlot)
}

function saveAnyway() {
  slotConfirmOpen.value = false
  save()
}

async function save() {
  if (contentImages.busy) {
    submitError.value = IMAGE_BUSY_MESSAGE
    return
  }
  const payload = {
    boardType: form.boardType,
    title: form.title.trim(),
    content: fullContent.value,
    problemId: form.problemId === '' ? null : Number(form.problemId),
  }

  submitting.value = true
  try {
    let boardId = route.params.boardId
    if (isNotice.value) {
      const { data } = await createNotice(payload)
      saved = true
      router.replace({ name: 'admin-boards', query: { detail: data.boardId } })
      return
    }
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
  if (isNotice.value) router.push({ name: 'admin-boards' })
  else if (isEdit.value)
    router.push({ name: 'board-detail', params: { boardId: route.params.boardId } })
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
    <h1 class="page-title">{{ isNotice ? '공지 작성' : isEdit ? '게시글 수정' : '글쓰기' }}</h1>
    <p v-if="isNotice" class="alert alert-info notice-info">
      등록하면 공지로 고정되어 게시글 목록 첫 페이지 맨 위에 보여요. 작성자는 관리자 본인으로
      표시돼요.
    </p>
    <p class="page-desc">
      수식은 <code>$x^2$</code> 처럼 $ 로, 한 줄 수식은 <code>$$...$$</code> 로 감싸 주세요. 아래
      버튼으로 수식을 넣고 Tab 으로 빈칸을 이동할 수 있어요. 사진은 버튼 · 붙여넣기 · 끌어 놓기로
      넣을 수 있어요. 쓰는 동안 미리보기로 등록될 모습을 확인할 수 있어요.
    </p>

    <div v-if="loading" class="card state-box">게시글을 불러오는 중…</div>

    <div v-else-if="loadError" class="card state-box">
      <p>{{ loadError }}</p>
      <RouterLink :to="{ name: 'boards' }" class="text-link">목록으로</RouterLink>
    </div>

    <div v-else class="editor">
      <!-- 좁은 화면 전용: 작성 / 미리보기 전환 (넓은 화면에서는 좌우로 함께 보여요) -->
      <div class="pane-tabs" role="tablist" aria-label="글쓰기 화면 전환">
        <button
          id="tab-write"
          type="button"
          role="tab"
          class="pane-tab"
          :class="{ active: activeTab === 'write' }"
          :aria-selected="activeTab === 'write'"
          aria-controls="pane-write"
          @click="activeTab = 'write'"
        >
          작성
        </button>
        <button
          id="tab-preview"
          type="button"
          role="tab"
          class="pane-tab"
          :class="{ active: activeTab === 'preview' }"
          :aria-selected="activeTab === 'preview'"
          aria-controls="pane-preview"
          @click="activeTab = 'preview'"
        >
          미리보기
        </button>
      </div>

      <form
        id="pane-write"
        class="card form pane"
        :class="{ inactive: activeTab !== 'write' }"
        novalidate
        @submit.prevent="submit"
      >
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
          <label for="content">내용<span class="required">*</span></label>
          <MathToolbar target="content" class="content-toolbar" />
          <textarea
            id="content"
            ref="contentEl"
            v-model="form.content"
            class="input textarea"
            :class="{ invalid: errors.content, dragging: contentImages.dragging }"
            rows="14"
            :maxlength="contentMaxLength"
            placeholder="내용을 입력하세요"
            @keydown="onContentKeydown"
            @paste="contentImages.onPaste"
            @dragover="contentImages.onDragOver"
            @dragleave="contentImages.onDragLeave"
            @drop="contentImages.onDrop"
          ></textarea>
          <ul v-if="contentThumbs.length" class="content-thumbs" aria-label="본문에 넣은 사진">
            <li v-for="thumb in contentThumbs" :key="thumb.fileName">
              <button
                type="button"
                class="thumb"
                title="눌러서 본문에서 찾기"
                @click="selectThumb(thumb)"
              >
                <span v-if="failedThumbs.has(thumb.fileName)" class="thumb-error"
                  >이미지를 불러오지 못했어요.</span
                >
                <img
                  v-else
                  :src="communityImageSrc(thumb.fileName)"
                  alt="사진"
                  loading="lazy"
                  decoding="async"
                  @error="failedThumbs.add(thumb.fileName)"
                />
              </button>
            </li>
          </ul>
          <span v-if="errors.content" class="field-error">{{ errors.content }}</span>
          <ImageAttachButton :uploader="contentImages" />
        </div>

        <p v-if="submitError" class="alert alert-error" role="alert">{{ submitError }}</p>

        <div class="actions">
          <button type="button" class="btn btn-secondary" @click="cancel">취소</button>
          <button
            type="submit"
            class="btn btn-primary"
            :disabled="submitting || contentImages.busy"
          >
            {{
              submitting
                ? '저장 중…'
                : contentImages.busy
                  ? '사진 올리는 중…'
                  : isEdit
                    ? '수정 완료'
                    : '등록'
            }}
          </button>
        </div>
      </form>

      <!-- 상세 화면의 게시글 본문과 같은 모양으로 보여 준다. -->
      <aside
        id="pane-preview"
        class="card post pane preview-pane"
        :class="{ inactive: activeTab !== 'preview' }"
        aria-label="게시글 미리보기"
      >
        <p class="preview-caption">미리보기 · 등록하면 이렇게 보여요</p>
        <header class="post-head">
          <div class="title-row">
            <BoardTypeBadge :type="form.boardType" />
            <h2 class="post-title" :class="{ empty: !form.title.trim() }">
              {{ form.title.trim() || '제목을 입력해 주세요' }}
            </h2>
          </div>
          <div class="meta">
            <span>{{ auth.member?.nickname ?? '나' }}</span>
            <span>{{ isEdit ? '수정 중' : '작성 중' }}</span>
          </div>
        </header>
        <section v-if="previewProblemId" class="problem">
          <span class="problem-label">문제 #{{ previewProblemId }}</span>
          <p class="problem-note">등록하면 이 자리에 문제 내용이 함께 보여요.</p>
        </section>
        <MathContent
          v-if="previewContent.trim()"
          :content="previewContent"
          images
          class="post-body"
        />
        <p v-else class="post-body preview-empty">
          내용을 입력하면 여기에 바로 보여요. 수식이 어떻게 나오는지도 함께 확인할 수 있어요.
        </p>
      </aside>
    </div>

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
  max-width: var(--content-width);
  margin: 0 auto;
}

.notice-info {
  margin: 0 0 12px;
}

/* 넓은 화면: 왼쪽 작성 · 오른쪽 미리보기 */
.editor {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

.pane-tabs {
  display: none;
}

.preview-pane {
  position: sticky;
  top: 80px; /* 고정 헤더(64px) 아래 */
  max-height: calc(100vh - 96px);
  overflow-y: auto;
}

.preview-caption {
  margin: 0 0 14px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--color-text-muted);
}

/* 아래 post-* · problem 은 BoardDetailView 의 게시글 스타일과 같게 맞춘다. */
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

.post-title.empty {
  color: var(--color-text-muted);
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

.problem-label {
  font-weight: 700;
  color: var(--color-primary);
}

.problem-note {
  margin: 6px 0 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.post-body {
  margin-top: 20px;
  min-height: 80px;
}

.preview-empty {
  margin-bottom: 0;
  color: var(--color-text-muted);
  line-height: 1.6;
}

/* 좁은 화면: 작성 / 미리보기 탭으로 하나씩 */
@media (max-width: 1023px) {
  .editor {
    grid-template-columns: minmax(0, 1fr);
    gap: 12px;
  }

  .pane-tabs {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 4px;
    padding: 4px;
    border: 1px solid var(--color-border);
    border-radius: var(--radius);
    background: var(--color-surface-subtle);
  }

  .pane-tab {
    min-height: 40px;
    border: none;
    border-radius: var(--radius-sm);
    background: none;
    color: var(--color-text-sub);
    font: inherit;
    font-weight: 600;
    cursor: pointer;
  }

  .pane-tab.active {
    background: var(--color-surface);
    color: var(--color-primary);
    box-shadow: var(--shadow-xs);
  }

  .pane.inactive {
    display: none;
  }

  .preview-pane {
    position: static;
    max-height: none;
    overflow: visible;
  }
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
  min-height: 320px;
  resize: vertical;
  line-height: 1.7;
}

.textarea.dragging {
  border-color: var(--color-primary);
  outline: 2px dashed var(--color-primary);
  outline-offset: -4px;
  background: var(--color-primary-soft);
}

.content-thumbs {
  display: flex;
  gap: 8px;
  margin: 0;
  padding: 2px 0 4px;
  list-style: none;
  overflow-x: auto;
}

.thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  padding: 0;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-bg);
  cursor: pointer;
}

.thumb:hover {
  border-color: var(--color-primary);
}

.thumb:focus-visible {
  outline: 2px solid var(--color-primary);
  outline-offset: 2px;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.thumb-error {
  padding: 4px;
  color: var(--color-text-sub);
  font-size: 11px;
  line-height: 1.3;
  word-break: keep-all;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
