<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import {
  createStudyLog,
  deleteStudyLog,
  getStudyLogDetail,
  getStudyLogs,
  updateStudyLog,
} from '@/api/study'
import MathContent from '@/components/common/MathContent.vue'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import { formatMathPreview } from '@/utils/mathPreview'

const emit = defineEmits(['changed'])

function todayIso() {
  const now = new Date()
  const y = now.getFullYear()
  const m = String(now.getMonth() + 1).padStart(2, '0')
  const d = String(now.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

const filters = reactive({
  fromDate: '',
  toDate: '',
})

const logs = ref([])
const loading = ref(false)
const errorMessage = ref('')
const noticeMessage = ref('')

// 새 학습 일지 작성 폼 상태
const showCreateForm = ref(false)
const creating = ref(false)
const createForm = reactive({
  studyDate: todayIso(),
  title: '',
  memo: '',
})

// 인라인 수정 상태
const editingId = ref(null)
const updating = ref(false)
const editForm = reactive({
  studyDate: '',
  title: '',
  memo: '',
})

// 삭제 상태
const deletingId = ref(null)

// 세션 상세 펼치기 상태
const expandedId = ref(null)
const detailLoadingId = ref(null)
const detailCache = reactive({})
const detailErrors = reactive({})

async function fetchLogs() {
  loading.value = true
  errorMessage.value = ''
  try {
    const params = {}
    if (filters.fromDate) params.fromDate = filters.fromDate
    if (filters.toDate) params.toDate = filters.toDate
    const { data } = await getStudyLogs(params)
    logs.value = data ?? []
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '학습 일지 목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.fromDate = ''
  filters.toDate = ''
  fetchLogs()
}

function openCreateForm() {
  noticeMessage.value = ''
  errorMessage.value = ''
  createForm.studyDate = todayIso()
  createForm.title = ''
  createForm.memo = ''
  showCreateForm.value = true
}

async function handleCreate() {
  if (createForm.title.length > 150) {
    errorMessage.value = '제목은 150자 이하로 입력해 주세요.'
    return
  }
  creating.value = true
  errorMessage.value = ''
  noticeMessage.value = ''
  try {
    await createStudyLog({
      studyDate: createForm.studyDate || todayIso(),
      title: createForm.title.trim() || null,
      memo: createForm.memo.trim() || null,
    })
    showCreateForm.value = false
    noticeMessage.value = '새 학습 일지를 기록했어요.'
    await fetchLogs()
    emit('changed')
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '학습 일지 생성에 실패했어요.')
  } finally {
    creating.value = false
  }
}

function startEdit(log) {
  noticeMessage.value = ''
  errorMessage.value = ''
  editingId.value = log.logId
  editForm.studyDate = log.studyDate || todayIso()
  editForm.title = log.title ?? ''
  editForm.memo = log.memo ?? ''
}

function cancelEdit() {
  editingId.value = null
}

async function handleUpdate(logId) {
  if (editForm.title.length > 150) {
    errorMessage.value = '제목은 150자 이하로 입력해 주세요.'
    return
  }
  updating.value = true
  errorMessage.value = ''
  noticeMessage.value = ''
  try {
    await updateStudyLog(logId, {
      studyDate: editForm.studyDate || todayIso(),
      title: editForm.title.trim() || null, // 제목은 서버가 빈 값을 받아도 기존 제목을 유지한다
      memo: editForm.memo.trim(),
    })
    editingId.value = null
    noticeMessage.value = '학습 일지를 수정했어요.'
    await fetchLogs()
    if (expandedId.value === logId) {
      await loadDetail(logId, true)
    }
    emit('changed')
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '학습 일지 수정에 실패했어요.')
  } finally {
    updating.value = false
  }
}

async function handleDelete(log) {
  const warnText =
    log.solvedCount > 0
      ? `이 학습 일지를 삭제할까요?\n포함된 ${log.solvedCount}건의 문제 풀이 및 오답 기록도 함께 삭제됩니다.`
      : '이 학습 일지를 삭제할까요?'
  if (!window.confirm(warnText)) return

  deletingId.value = log.logId
  errorMessage.value = ''
  noticeMessage.value = ''
  try {
    await deleteStudyLog(log.logId)
    if (expandedId.value === log.logId) expandedId.value = null
    delete detailCache[log.logId]
    noticeMessage.value = '학습 일지를 삭제했어요.'
    await fetchLogs()
    emit('changed')
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '학습 일지 삭제에 실패했어요.')
  } finally {
    deletingId.value = null
  }
}

async function loadDetail(logId, force = false) {
  if (!force && detailCache[logId]) return
  detailLoadingId.value = logId
  detailErrors[logId] = ''
  try {
    const { data } = await getStudyLogDetail(logId)
    detailCache[logId] = data
  } catch (error) {
    detailErrors[logId] = getErrorMessage(error, '풀이 상세 내역을 불러오지 못했어요.')
  } finally {
    detailLoadingId.value = null
  }
}

async function toggleDetail(logId) {
  if (expandedId.value === logId) {
    expandedId.value = null
    return
  }
  expandedId.value = logId
  await loadDetail(logId)
}

function accuracyRate(log) {
  if (!log.solvedCount) return 0
  return Math.round((log.correctCount / log.solvedCount) * 100)
}

function isDetailCorrect(item) {
  return Boolean(item.correct ?? item.isCorrect)
}

function isDetailWrongNote(item) {
  return Boolean(item.wrongNote ?? item.isWrongNote)
}

function isDetailResolved(item) {
  return Boolean(item.resolved ?? item.isResolved)
}

function formatSeconds(sec) {
  if (sec == null) return ''
  if (sec < 60) return `${sec}초`
  const min = Math.floor(sec / 60)
  const rem = sec % 60
  return rem ? `${min}분 ${rem}초` : `${min}분`
}

onMounted(fetchLogs)
</script>

<template>
  <section class="log-panel">
    <!-- 상단 필터 및 작성 버튼 -->
    <div class="card toolbar">
      <form class="date-filter" @submit.prevent="fetchLogs">
        <div class="date-inputs">
          <label class="date-field">
            <span class="field-label">시작일</span>
            <input v-model="filters.fromDate" type="date" class="input date-input" />
          </label>
          <span class="date-sep" aria-hidden="true">~</span>
          <label class="date-field">
            <span class="field-label">종료일</span>
            <input v-model="filters.toDate" type="date" class="input date-input" />
          </label>
        </div>

        <div class="filter-btns">
          <button type="submit" class="btn btn-secondary btn-sm">기간 조회</button>
          <button v-if="filters.fromDate || filters.toDate" type="button" class="btn btn-secondary btn-sm"
            @click="resetFilters">
            전체 보기
          </button>
        </div>
      </form>

      <button type="button" class="btn btn-primary create-toggle-btn"
        @click="showCreateForm ? (showCreateForm = false) : openCreateForm()">
        {{ showCreateForm ? '작성 닫기' : '+ 새 학습 일지 작성' }}
      </button>
    </div>

    <!-- 안내 / 에러 배너 -->
    <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>
    <p v-if="noticeMessage" class="alert alert-success" role="status">{{ noticeMessage }}</p>

    <!-- 새 학습 일지 생성 폼 -->
    <form v-if="showCreateForm" class="card editor-card" @submit.prevent="handleCreate">
      <h2 class="editor-title">새 학습 일지 작성</h2>
      <div class="editor-row">
        <label class="form-field date-col">
          <span class="field-label">학습 날짜</span>
          <input v-model="createForm.studyDate" type="date" class="input" required />
        </label>
        <label class="form-field title-col">
          <span class="field-label">세션 제목 (최대 150자)</span>
          <input v-model="createForm.title" type="text" class="input" maxlength="150" placeholder="예: 고1 이차부등식 집중 풀이" />
        </label>
      </div>
      <label class="form-field">
        <span class="field-label">학습 회고 메모</span>
        <textarea v-model="createForm.memo" rows="3" class="input textarea"
          placeholder="오늘 헷갈렸던 개념이나 다음에 복습할 포인트를 남겨보세요."></textarea>
      </label>
      <div class="editor-actions">
        <button type="button" class="btn btn-secondary" @click="showCreateForm = false">취소</button>
        <button type="submit" class="btn btn-primary" :disabled="creating">
          {{ creating ? '저장 중…' : '학습 일지 저장' }}
        </button>
      </div>
    </form>

    <!-- 목록 상태 -->
    <div v-if="loading" class="log-list">
      <div v-for="n in 3" :key="n" class="card">
        <div class="skeleton" style="height: 22px; width: 52%; margin-bottom: 12px"></div>
        <div class="skeleton" style="height: 36px; width: 100%"></div>
      </div>
    </div>

    <div v-else-if="logs.length === 0" class="state-box">
      <p class="empty-title">등록된 학습 일지가 없습니다.</p>
      <p class="empty-sub">문제를 풀면 오늘 날짜 일지가 자동 생성되며, 직접 작성할 수도 있어요.</p>
    </div>

    <!-- 학습 일지 카드 리스트 -->
    <ul v-else class="log-list">
      <li v-for="log in logs" :key="log.logId" class="card log-card">
        <!-- 인라인 수정 모드 -->
        <form v-if="editingId === log.logId" class="edit-form" @submit.prevent="handleUpdate(log.logId)">
          <div class="editor-row">
            <label class="form-field date-col">
              <span class="field-label">학습 날짜</span>
              <input v-model="editForm.studyDate" type="date" class="input" required
                :disabled="log.solvedCount > 0" />
            </label>
            <label class="form-field title-col">
              <span class="field-label">세션 제목</span>
              <input v-model="editForm.title" type="text" class="input" maxlength="150" />
            </label>
          </div>
          <label class="form-field">
            <span class="field-label">학습 회고 메모</span>
            <textarea v-model="editForm.memo" rows="3" class="input textarea"></textarea>
          </label>
          <div class="editor-actions">
            <button type="button" class="btn btn-secondary btn-sm" @click="cancelEdit">취소</button>
            <button type="submit" class="btn btn-primary btn-sm" :disabled="updating">
              {{ updating ? '수정 중…' : '수정 완료' }}
            </button>
          </div>
        </form>

        <!-- 일반 조회 모드 -->
        <template v-else>
          <div class="log-head">
            <div class="log-title-wrap">
              <span class="date-badge">{{ log.studyDate }}</span>
              <h3 class="log-title">{{ log.title || '일일 수학 학습 세션' }}</h3>
            </div>
            <div class="log-stats">
              <span class="stat-pill">풀이 {{ log.solvedCount }}문항</span>
              <span v-if="log.solvedCount > 0" class="stat-pill pill-acc">
                정답 {{ log.correctCount }} ({{ accuracyRate(log) }}%)
              </span>
            </div>
          </div>

          <p v-if="log.memo" class="log-memo">{{ log.memo }}</p>

          <div class="log-foot">
            <span class="log-meta">생성: {{ formatDateTime(log.createdAt) }}</span>
            <div class="log-actions">
              <button type="button" class="btn btn-secondary btn-sm detail-btn" @click="toggleDetail(log.logId)">
                {{ expandedId === log.logId ? '풀이 내역 접기 ▲' : `풀이 내역 (${log.solvedCount}) ▼` }}
              </button>
              <button type="button" class="btn btn-secondary btn-sm" @click="startEdit(log)">
                수정
              </button>
              <button type="button" class="btn btn-danger btn-sm" :disabled="deletingId === log.logId"
                @click="handleDelete(log)">
                {{ deletingId === log.logId ? '삭제 중…' : '삭제' }}
              </button>
            </div>
          </div>

          <!-- 세션 소속 풀이 상세 패널 -->
          <div v-if="expandedId === log.logId" class="detail-panel">
            <div v-if="detailLoadingId === log.logId" class="detail-skeletons">
              <div class="skeleton" style="height: 58px; width: 100%"></div>
              <div class="skeleton" style="height: 58px; width: 100%"></div>
            </div>
            <p v-else-if="detailErrors[log.logId]" class="alert alert-error" role="alert">
              {{ detailErrors[log.logId] }}
            </p>
            <p v-else-if="!detailCache[log.logId]?.details?.length" class="detail-state">
              이 세션에 연결된 문제 풀이 기록이 없습니다.
            </p>

            <ul v-else class="detail-list">
              <li v-for="item in detailCache[log.logId].details" :key="item.detailId" class="detail-item">
                <div class="detail-top">
                  <div class="detail-badges">
                    <span class="pill" :class="isDetailCorrect(item) ? 'pill-ok' : 'pill-wrong'">
                      {{ isDetailCorrect(item) ? '정답' : '오답' }}
                    </span>
                    <span v-if="item.category" class="pill pill-cat">{{ item.category }}</span>
                    <span v-if="item.difficulty" class="pill pill-sub">난이도 {{ item.difficulty }}</span>
                    <span v-if="item.conceptName" class="pill pill-concept">
                      <MathContent :content="item.conceptName" inline />
                    </span>
                    <span v-if="isDetailWrongNote(item)" class="pill"
                      :class="isDetailResolved(item) ? 'pill-ok' : 'pill-warn'">
                      {{ isDetailResolved(item) ? '오답 극복 완료' : '오답노트 등록' }}
                    </span>
                  </div>
                  <span v-if="item.solvedSeconds != null" class="time-text">
                    {{ formatSeconds(item.solvedSeconds) }}
                  </span>
                </div>

                <MathContent v-if="item.questionText" :content="formatMathPreview(item.questionText, 120)"
                  class="detail-preview" />

                <div class="detail-bottom">
                  <div class="answer-info">
                    <span v-if="item.problemId" class="problem-id">#{{ item.problemId }}</span>
                    <span v-if="item.submittedAnswer != null">
                      내 답안:
                      <strong>
                        <MathContent :content="String(item.submittedAnswer)" inline />
                      </strong>
                    </span>
                    <span v-if="item.correctAnswer != null">
                      정답:
                      <strong>
                        <MathContent :content="String(item.correctAnswer)" inline />
                      </strong>
                    </span>
                    <span v-if="item.wrongReason" class="reason-tag">원인: {{ item.wrongReason }}</span>
                  </div>

                  <div class="detail-links">
                    <RouterLink v-if="isDetailWrongNote(item) && item.detailId"
                      :to="{ name: 'wrong-note-detail', params: { detailId: item.detailId } }" class="text-link">
                      오답 처방전
                    </RouterLink>
                    <RouterLink v-if="item.problemId"
                      :to="{ name: 'problem-solve', params: { problemId: item.problemId } }" class="text-link">
                      문제 다시 풀기 →
                    </RouterLink>
                  </div>
                </div>
              </li>
            </ul>
          </div>
        </template>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.log-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 14px;
  flex-wrap: wrap;
  padding: 18px 20px;
}

.date-filter {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}

.date-inputs {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

.date-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.field-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.date-input {
  width: 152px;
}

.date-sep {
  padding-bottom: 10px;
  color: var(--color-text-muted);
}

.filter-btns {
  display: flex;
  gap: 8px;
}

.editor-card,
.edit-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.editor-card {
  border-color: var(--color-primary-border);
  background: linear-gradient(180deg, #ffffff 0%, #f8faff 100%);
}

.editor-title {
  margin: 0;
  font-size: 16.5px;
  font-weight: 800;
}

.editor-row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.form-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.date-col {
  width: 174px;
}

.title-col {
  flex: 1;
  min-width: 220px;
}

.textarea {
  height: auto;
  resize: vertical;
  min-height: 84px;
  padding: 10px 12px;
  font-family: inherit;
  line-height: 1.6;
}

.editor-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.empty-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text);
}

.empty-sub {
  margin: 6px 0 0;
  font-size: 13.5px;
}

.log-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.log-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px 22px;
}

.log-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.log-title-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.date-badge {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.log-title {
  margin: 0;
  font-size: 16.5px;
  font-weight: 800;
}

.log-stats {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.stat-pill {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font-size: 12px;
  font-weight: 700;
}

.pill-acc {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.log-memo {
  margin: 0;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  font-size: 14px;
  white-space: pre-line;
  color: var(--color-text);
}

.log-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
}

.log-meta {
  font-size: 12px;
  color: var(--color-text-muted);
}

.log-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.btn-sm {
  min-height: 36px;
  padding: 0 13px;
  font-size: 13px;
}

.detail-panel {
  margin-top: 4px;
  padding: 14px;
  border-radius: 14px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
}

.detail-skeletons {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.detail-state {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
  text-align: center;
  padding: 12px 0;
}

.detail-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.detail-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
}

.detail-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.detail-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pill {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.pill-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.pill-wrong,
.pill-warn {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.pill-cat {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.pill-sub {
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
}

.pill-concept {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.time-text {
  font-size: 12px;
  color: var(--color-text-muted);
}

.detail-preview {
  font-size: 14px;
  line-height: 1.6;
  overflow-x: auto;
}

.detail-bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-size: 13px;
}

.answer-info {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  color: var(--color-text-sub);
}

.answer-info strong {
  color: var(--color-text);
  margin-left: 3px;
}

.problem-id {
  font-weight: 700;
  color: var(--color-text-muted);
}

.reason-tag {
  color: var(--color-warn);
  font-weight: 700;
}

.detail-links {
  display: flex;
  gap: 12px;
  font-weight: 700;
}

@media (max-width: 640px) {
  .toolbar {
    flex-direction: column;
    align-items: stretch;
    padding: 16px;
  }

  .date-filter {
    flex-direction: column;
    align-items: stretch;
  }

  .date-inputs {
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: end;
  }

  .date-input {
    width: 100%;
    min-width: 0;
  }

  .filter-btns {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(100px, 1fr));
  }

  .create-toggle-btn,
  .date-col,
  .title-col {
    width: 100%;
    min-width: 0;
  }

  .editor-actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .log-card {
    padding: 16px;
  }

  .log-actions {
    width: 100%;
  }

  .log-actions .detail-btn {
    flex: 1 1 100%;
  }

  .log-actions .btn:not(.detail-btn) {
    flex: 1;
  }
}
</style>
