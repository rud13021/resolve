<script setup>
import { computed, reactive, ref, watch } from 'vue'
import {
  addAdminBannedWord,
  createAdminSiteNotice,
  deleteAdminBannedWord,
  deleteAdminSiteNotice,
  getAdminBannedWords,
  getAdminSiteNotices,
  updateAdminBannedWord,
  updateAdminSiteNotice,
} from '@/api/admin'
import AdminConfirmModal from '@/components/admin/AdminConfirmModal.vue'
import AdminStatusBadge from '@/components/admin/AdminStatusBadge.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import { useAdminQuery } from '@/composables/useAdminQuery'
import { SITE_NOTICE_LEVELS, SITE_NOTICE_PHASES, labelOf, toneOf } from '@/constants/admin'
import { useToastStore } from '@/stores/toast'
import { formatDateTime } from '@/utils/date'
import { getAdminErrorMessage, getErrorField } from '@/utils/error'

/**
 * 운영 도구: 서비스 공지 배너(F1334) · 금칙어(F1335). 탭은 tab 쿼리(notices | words).
 * 배너는 기간 안에만 일반 화면 상단에 뜬다 (동시에 3개까지). 금칙어는 다음 글 · 댓글 작성 · 수정부터 적용된다.
 */
const TABS = [
  { value: 'notices', label: '공지 배너' },
  { value: 'words', label: '금칙어' },
]
const MESSAGE_MAX = 200
const WORD_MAX = 50

const toast = useToastStore()
const { page, pick, updateQuery, changePage } = useAdminQuery()
const tab = computed(() => pick('tab', ['notices', 'words']) ?? 'notices')
const setTab = (value) =>
  updateQuery({ tab: value === 'notices' ? undefined : value, page: undefined, phase: undefined })

/* ═════ 공지 배너 ═════ */
const phase = computed(() =>
  pick(
    'phase',
    SITE_NOTICE_PHASES.map((p) => p.value),
  ),
)
const notices = ref(null)
const noticesLoading = ref(false)
const noticesError = ref('')

async function loadNotices() {
  noticesLoading.value = true
  noticesError.value = ''
  try {
    const { data } = await getAdminSiteNotices({ phase: phase.value, page: page.value, size: 20 })
    notices.value = data
  } catch (error) {
    notices.value = null
    noticesError.value = getAdminErrorMessage(error, '공지 배너를 불러오지 못했어요.')
  } finally {
    noticesLoading.value = false
  }
}
watch(
  [tab, phase, page],
  () => {
    if (tab.value === 'notices') loadNotices()
  },
  { immediate: true },
)

const NOTICE_COLUMNS = [
  { key: 'phase', label: '상태', nowrap: true },
  { key: 'message', label: '문구', width: '50%' },
  { key: 'period', label: '기간', nowrap: true },
  { key: 'actions', label: '', align: 'right', nowrap: true },
]

/** datetime-local 값 (KST 기준 'yyyy-MM-ddTHH:mm') */
function localInput(date) {
  const parts = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Seoul',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
  return parts.replace(' ', 'T')
}

const emptyForm = () => ({
  message: '',
  level: 'INFO',
  startsAt: '',
  endsAt: localInput(new Date(Date.now() + 24 * 3600 * 1000)),
})
const form = reactive(emptyForm())
const formErrors = reactive({})
const editingId = ref(null)
const saving = ref(false)

function resetForm() {
  Object.assign(form, emptyForm())
  Object.keys(formErrors).forEach((key) => delete formErrors[key])
  editingId.value = null
}

function editNotice(notice) {
  Object.assign(form, {
    message: notice.message,
    level: notice.level,
    startsAt: notice.startsAt.slice(0, 16),
    endsAt: notice.endsAt.slice(0, 16),
  })
  Object.keys(formErrors).forEach((key) => delete formErrors[key])
  editingId.value = notice.noticeId
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function validateForm() {
  Object.keys(formErrors).forEach((key) => delete formErrors[key])
  const message = form.message.trim()
  if (!message) formErrors.message = '문구를 입력해 주세요.'
  else if (message.length > MESSAGE_MAX)
    formErrors.message = `문구는 ${MESSAGE_MAX}자 이하로 입력해 주세요.`
  if (!form.endsAt) formErrors.endsAt = '끝나는 시각을 골라 주세요.'
  else if (form.startsAt && form.endsAt <= form.startsAt)
    formErrors.endsAt = '끝나는 시각은 시작 시각보다 뒤여야 해요.'
  return Object.keys(formErrors).length === 0
}

async function saveNotice() {
  if (!validateForm() || saving.value) return
  saving.value = true
  const payload = {
    message: form.message.trim(),
    level: form.level,
    startsAt: form.startsAt || null,
    endsAt: form.endsAt,
  }
  try {
    if (editingId.value) {
      await updateAdminSiteNotice(editingId.value, payload)
      toast.success('공지 배너를 수정했어요.')
    } else {
      await createAdminSiteNotice(payload)
      toast.success('공지 배너를 등록했어요.')
    }
    resetForm()
    loadNotices()
  } catch (error) {
    const field = getErrorField(error)
    const message = getAdminErrorMessage(error, '공지 배너를 저장하지 못했어요.')
    if (field && field in form) formErrors[field] = message
    else toast.error(message)
  } finally {
    saving.value = false
  }
}

const deletingNotice = ref(null)
const deleteNoticeOpen = computed({
  get: () => deletingNotice.value !== null,
  set: (value) => {
    if (!value && !saving.value) deletingNotice.value = null
  },
})

async function confirmDeleteNotice() {
  saving.value = true
  try {
    await deleteAdminSiteNotice(deletingNotice.value.noticeId)
    if (editingId.value === deletingNotice.value.noticeId) resetForm()
    toast.success('공지 배너를 삭제했어요.')
    deletingNotice.value = null
    loadNotices()
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '공지 배너를 삭제하지 못했어요.'))
  } finally {
    saving.value = false
  }
}

const setPhase = (event) => updateQuery({ phase: event.target.value || undefined, page: undefined })

/* ═════ 금칙어 ═════ */
const keyword = computed(() => pick('keyword'))
const keywordInput = ref(keyword.value ?? '')
const words = ref(null)
const wordsLoading = ref(false)
const wordsError = ref('')

async function loadWords() {
  wordsLoading.value = true
  wordsError.value = ''
  try {
    const { data } = await getAdminBannedWords({
      keyword: keyword.value,
      page: page.value,
      size: 50,
    })
    words.value = data
  } catch (error) {
    words.value = null
    wordsError.value = getAdminErrorMessage(error, '금칙어를 불러오지 못했어요.')
  } finally {
    wordsLoading.value = false
  }
}
watch(
  [tab, keyword, page],
  () => {
    if (tab.value === 'words') loadWords()
  },
  { immediate: true },
)

const WORD_COLUMNS = [
  { key: 'word', label: '금칙어', width: '40%' },
  { key: 'createdBy', label: '등록', nowrap: true },
  { key: 'updatedAt', label: '마지막 변경', nowrap: true },
  { key: 'actions', label: '', align: 'right', nowrap: true },
]

const newWord = ref('')
const newWordError = ref('')
watch(newWord, () => {
  newWordError.value = ''
})
const wordBusy = ref(false)

async function addWord() {
  const word = newWord.value.trim()
  newWordError.value = ''
  if (word.replace(/\s/g, '').length < 2 || word.length > WORD_MAX) {
    newWordError.value = `금칙어는 2 ~ ${WORD_MAX}자로 입력해 주세요.`
    return
  }
  wordBusy.value = true
  try {
    await addAdminBannedWord(word)
    toast.success('금칙어를 등록했어요.')
    newWord.value = ''
    loadWords()
  } catch (error) {
    newWordError.value = getAdminErrorMessage(error, '금칙어를 등록하지 못했어요.')
  } finally {
    wordBusy.value = false
  }
}

const editingWordId = ref(null)
const editingWord = ref('')

function startEditWord(row) {
  editingWordId.value = row.wordId
  editingWord.value = row.word
}

async function saveWord(row) {
  const word = editingWord.value.trim()
  if (word === row.word) {
    editingWordId.value = null
    return
  }
  wordBusy.value = true
  try {
    await updateAdminBannedWord(row.wordId, word)
    toast.success('금칙어를 수정했어요.')
    editingWordId.value = null
    loadWords()
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '금칙어를 수정하지 못했어요.'))
  } finally {
    wordBusy.value = false
  }
}

const deletingWord = ref(null)
const deleteWordOpen = computed({
  get: () => deletingWord.value !== null,
  set: (value) => {
    if (!value && !wordBusy.value) deletingWord.value = null
  },
})

async function confirmDeleteWord() {
  wordBusy.value = true
  try {
    await deleteAdminBannedWord(deletingWord.value.wordId)
    toast.success('금칙어를 삭제했어요.')
    deletingWord.value = null
    loadWords()
  } catch (error) {
    toast.error(getAdminErrorMessage(error, '금칙어를 삭제하지 못했어요.'))
  } finally {
    wordBusy.value = false
  }
}

const searchWords = () =>
  updateQuery({ keyword: keywordInput.value.trim() || undefined, page: undefined })
</script>

<template>
  <section class="ops-page">
    <div class="tabs" role="tablist" aria-label="운영 도구">
      <button
        v-for="item in TABS"
        :key="item.value"
        type="button"
        role="tab"
        class="tab"
        :class="{ active: tab === item.value }"
        :aria-selected="tab === item.value"
        @click="setTab(item.value)"
      >
        {{ item.label }}
      </button>
    </div>

    <!-- 공지 배너 -->
    <template v-if="tab === 'notices'">
      <form class="card notice-form" novalidate @submit.prevent="saveNotice">
        <h2 class="section-title">{{ editingId ? `배너 #${editingId} 수정` : '새 배너' }}</h2>
        <p class="section-desc">
          기간 안에만 모든 일반 화면 상단에 떠요. 사용자가 닫으면 그 배너는 다시 보이지 않아요.
        </p>

        <label class="field">
          <span class="field-label">문구</span>
          <textarea
            v-model="form.message"
            class="input"
            rows="2"
            :maxlength="MESSAGE_MAX"
            placeholder="예: 12월 24일 02:00 ~ 04:00 서버 점검이 있어요."
            :aria-invalid="!!formErrors.message"
          />
          <span class="field-foot">
            <span v-if="formErrors.message" class="field-error">{{ formErrors.message }}</span>
            <span class="counter">{{ form.message.trim().length }} / {{ MESSAGE_MAX }}</span>
          </span>
        </label>

        <div class="form-row">
          <label class="field">
            <span class="field-label">종류</span>
            <select v-model="form.level" class="input">
              <option v-for="level in SITE_NOTICE_LEVELS" :key="level.value" :value="level.value">
                {{ level.label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span class="field-label">시작 <small>(비우면 지금)</small></span>
            <input v-model="form.startsAt" class="input" type="datetime-local" />
            <span v-if="formErrors.startsAt" class="field-error">{{ formErrors.startsAt }}</span>
          </label>
          <label class="field">
            <span class="field-label">종료</span>
            <input
              v-model="form.endsAt"
              class="input"
              type="datetime-local"
              :min="form.startsAt || undefined"
              :aria-invalid="!!formErrors.endsAt"
            />
            <span v-if="formErrors.endsAt" class="field-error">{{ formErrors.endsAt }}</span>
          </label>
        </div>
        <p class="hint">기간은 90일까지 정할 수 있어요. 시각은 한국 시간이에요.</p>

        <div v-if="form.message.trim()" class="banner-preview" :class="`level-${form.level}`">
          <span class="preview-tag">미리보기</span>
          {{ form.message.trim() }}
        </div>

        <div class="form-actions">
          <button v-if="editingId" type="button" class="btn btn-secondary" @click="resetForm">
            수정 취소
          </button>
          <button type="submit" class="btn btn-primary" :disabled="saving">
            {{ editingId ? '수정 저장' : '배너 등록' }}
          </button>
        </div>
      </form>

      <div class="list-head">
        <h2 class="section-title">배너 목록</h2>
        <select
          class="input phase-select"
          :value="phase ?? ''"
          aria-label="상태"
          @change="setPhase"
        >
          <option value="">전체 상태</option>
          <option v-for="p in SITE_NOTICE_PHASES" :key="p.value" :value="p.value">
            {{ p.label }}
          </option>
        </select>
      </div>
      <AdminTable
        :columns="NOTICE_COLUMNS"
        :rows="notices?.content ?? []"
        row-key="noticeId"
        :loading="noticesLoading"
        :error="noticesError"
        empty-text="등록된 배너가 없어요."
        :selected-key="editingId"
        @row-click="editNotice"
        @retry="loadNotices"
      >
        <template #cell-phase="{ row }">
          <AdminStatusBadge
            :label="labelOf(SITE_NOTICE_PHASES, row.phase)"
            :tone="toneOf(SITE_NOTICE_PHASES, row.phase)"
          />
        </template>
        <template #cell-message="{ row }">
          <span class="message-cell">
            <AdminStatusBadge
              :label="labelOf(SITE_NOTICE_LEVELS, row.level)"
              :tone="toneOf(SITE_NOTICE_LEVELS, row.level)"
            />
            <span class="message-text">{{ row.message }}</span>
          </span>
        </template>
        <template #cell-period="{ row }">
          <span class="sub">
            {{ formatDateTime(row.startsAt) }} ~<br />{{ formatDateTime(row.endsAt) }}
          </span>
        </template>
        <template #cell-actions="{ row }">
          <button type="button" class="btn-link danger" @click.stop="deletingNotice = row">
            삭제
          </button>
        </template>
      </AdminTable>
      <AppPagination
        v-if="notices"
        :page="notices.page"
        :total-pages="notices.totalPages"
        @change="changePage"
      />
    </template>

    <!-- 금칙어 -->
    <template v-else>
      <div class="card word-card">
        <h2 class="section-title">금칙어 등록</h2>
        <p class="section-desc">
          게시글 제목 · 본문과 댓글에 들어 있으면 저장을 막아요. 대소문자 · 띄어쓰기는 무시하고
          찾아요. 사용자에게는 어떤 단어인지 알려 주지 않아요. 이미 올라간 글은 다시 검사하지 않고,
          관리자 공지는 검사하지 않아요.
        </p>
        <form class="word-form" novalidate @submit.prevent="addWord">
          <input
            v-model="newWord"
            class="input"
            :maxlength="WORD_MAX"
            placeholder="금칙어 (2 ~ 50자)"
            aria-label="새 금칙어"
            :aria-invalid="!!newWordError"
          />
          <button type="submit" class="btn btn-primary" :disabled="wordBusy">등록</button>
        </form>
        <p v-if="newWordError" class="field-error">{{ newWordError }}</p>
        <p class="hint">
          짧은 단어는 다른 낱말 안에서도 걸릴 수 있어요. (예: 두 글자 금칙어가 평범한 낱말에 들어
          있는 경우)
        </p>
      </div>

      <div class="list-head">
        <h2 class="section-title">
          금칙어 목록
          <span v-if="words" class="title-note">{{ words.totalElements.toLocaleString() }}개</span>
        </h2>
        <form class="search" role="search" @submit.prevent="searchWords">
          <input
            v-model="keywordInput"
            class="input"
            type="search"
            placeholder="검색"
            aria-label="금칙어 검색"
          />
          <button type="submit" class="btn btn-secondary">검색</button>
        </form>
      </div>
      <AdminTable
        :columns="WORD_COLUMNS"
        :rows="words?.content ?? []"
        row-key="wordId"
        :loading="wordsLoading"
        :error="wordsError"
        :empty-text="keyword ? '검색한 금칙어가 없어요.' : '등록된 금칙어가 없어요.'"
        @retry="loadWords"
      >
        <template #cell-word="{ row }">
          <form
            v-if="editingWordId === row.wordId"
            class="inline-edit"
            @submit.prevent="saveWord(row)"
          >
            <input
              v-model="editingWord"
              class="input"
              :maxlength="WORD_MAX"
              aria-label="금칙어 수정"
              @keydown.esc="editingWordId = null"
            />
            <button type="submit" class="btn btn-primary inline-btn" :disabled="wordBusy">
              저장
            </button>
            <button
              type="button"
              class="btn btn-secondary inline-btn"
              @click="editingWordId = null"
            >
              취소
            </button>
          </form>
          <span v-else class="word">{{ row.word }}</span>
        </template>
        <template #cell-createdBy="{ row }">
          <span class="sub">{{ row.createdByNickname ?? `관리자 #${row.createdBy}` }}</span>
        </template>
        <template #cell-updatedAt="{ row }">
          <span class="sub">{{ formatDateTime(row.updatedAt ?? row.createdAt) }}</span>
        </template>
        <template #cell-actions="{ row }">
          <span v-if="editingWordId !== row.wordId" class="row-actions">
            <button type="button" class="btn-link" @click="startEditWord(row)">수정</button>
            <button type="button" class="btn-link danger" @click="deletingWord = row">삭제</button>
          </span>
        </template>
      </AdminTable>
      <AppPagination
        v-if="words"
        :page="words.page"
        :total-pages="words.totalPages"
        @change="changePage"
      />
    </template>

    <AdminConfirmModal
      v-model:open="deleteNoticeOpen"
      title="공지 배너 삭제"
      confirm-label="삭제"
      danger
      :busy="saving"
      @confirm="confirmDeleteNotice"
    >
      <p class="confirm-text">
        「{{ deletingNotice?.message }}」<br />
        배너가 바로 사라져요. 되돌릴 수 없어요.
      </p>
    </AdminConfirmModal>

    <AdminConfirmModal
      v-model:open="deleteWordOpen"
      title="금칙어 삭제"
      confirm-label="삭제"
      danger
      :busy="wordBusy"
      @confirm="confirmDeleteWord"
    >
      <p class="confirm-text">
        「{{ deletingWord?.word }}」<br />
        다음 글 · 댓글부터 이 단어를 막지 않아요.
      </p>
    </AdminConfirmModal>
  </section>
</template>

<style scoped>
.ops-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-width: 1100px;
}

.tabs {
  display: flex;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.tab {
  padding: 10px 16px;
  border: none;
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14.5px;
  font-weight: 600;
  cursor: pointer;
}

.tab:hover {
  color: var(--color-text);
}

.tab.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-primary);
}

.section-title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin: 0;
  font-size: 16px;
}

.title-note {
  color: var(--color-text-sub);
  font-size: 13px;
  font-weight: 500;
}

.section-desc {
  margin: 6px 0 16px;
  color: var(--color-text-sub);
  font-size: 13.5px;
  line-height: 1.6;
}

.notice-form,
.word-card {
  display: flex;
  flex-direction: column;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.field-label {
  font-size: 13.5px;
  font-weight: 600;
}

.field-label small {
  color: var(--color-text-muted);
  font-weight: 500;
}

.field-foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

.counter {
  margin-left: auto;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.field-error {
  margin: 0;
  color: var(--color-danger);
  font-size: 13px;
}

textarea.input {
  resize: vertical;
}

.form-row {
  display: grid;
  grid-template-columns: 140px repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 12px;
}

.hint {
  margin: 8px 0 0;
  color: var(--color-text-muted);
  font-size: 12.5px;
}

.banner-preview {
  margin-top: 14px;
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--color-primary-soft);
  color: var(--color-text);
  font-size: 14px;
  overflow-wrap: anywhere;
}

.banner-preview.level-WARNING {
  background: var(--color-warn-bg);
}

.preview-tag {
  margin-right: 8px;
  color: var(--color-text-sub);
  font-size: 12px;
  font-weight: 600;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 16px;
}

.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 10px;
}

.phase-select {
  width: auto;
  min-height: 38px;
}

.message-cell {
  display: inline-flex;
  align-items: flex-start;
  gap: 8px;
}

.message-text {
  overflow-wrap: break-word;
}

.sub {
  color: var(--color-text-sub);
  font-size: 13px;
}

.btn-link.danger {
  color: var(--color-danger);
}

.word-form,
.search,
.inline-edit {
  display: flex;
  gap: 8px;
}

.word-form .input {
  max-width: 360px;
}

.search .input {
  width: 220px;
}

.inline-edit .input {
  max-width: 240px;
  min-height: 34px;
}

.inline-btn {
  min-height: 34px;
  padding: 0 12px;
  font-size: 13px;
}

.word {
  font-weight: 600;
  overflow-wrap: break-word;
}

.row-actions {
  display: inline-flex;
  gap: 12px;
}

.confirm-text {
  margin: 0;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

@media (max-width: 800px) {
  .form-row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
