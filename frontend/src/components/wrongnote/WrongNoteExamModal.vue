<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { getProblem } from '@/api/problem'
import MathContent from '@/components/common/MathContent.vue'
import { getErrorMessage } from '@/utils/error'

const props = defineProps({
  open: { type: Boolean, default: false },
  items: { type: Array, default: () => [] },
})

const emit = defineEmits(['close'])

const loading = ref(false)
const errorMessage = ref('')
const examProblems = ref([])
const duplicateSkipped = ref(0)

const options = reactive({
  title: 'Re:Solve 나만의 오답 클리닉 시험지',
  studentName: '',
  columns: 1, // 1 | 2
  spaceSize: 'medium', // 'compact' | 'medium' | 'wide'
  includeAnswers: true,
  includeWrongHint: false,
})

const todayLabel = computed(() => {
  const d = new Date()
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}.${m}.${day}`
})

function cleanChoiceText(value) {
  return String(value ?? '')
    .trim()
    .replace(/\s*\/\s*$/, '')
    .trim()
}

function parseChoices(raw) {
  if (!raw) return []
  if (Array.isArray(raw)) {
    return raw.map(cleanChoiceText).filter(Boolean)
  }

  const text = String(raw).trim()
  if (!text) return []

  if (text.startsWith('[') && text.endsWith(']')) {
    try {
      const parsed = JSON.parse(text)
      if (Array.isArray(parsed)) {
        return parsed.map(cleanChoiceText).filter(Boolean)
      }
    } catch {
      // JSON 배열이 아니면 문자열 파싱으로 진행
    }
  }

  // ①②③④⑤ 기호가 있으면 기호 기준으로 분리하고 보기 끝 '/' 구분자만 제거 (1/2 분수 보존)
  if (/[①②③④⑤]/.test(text)) {
    return text
      .split(/(?=[①②③④⑤])/)
      .map(cleanChoiceText)
      .filter(Boolean)
  }

  const lines = text
    .split(/\r?\n/)
    .map(cleanChoiceText)
    .filter(Boolean)
  if (lines.length > 1) return lines

  // 기호/줄바꿈 없이 ' / '로만 구분된 객관식 처리
  if ((text.match(/\s+\/\s+/g) || []).length >= 2) {
    return text
      .split(/\s+\/\s+/)
      .map(cleanChoiceText)
      .filter(Boolean)
  }

  return [cleanChoiceText(text)].filter(Boolean)
}

async function loadExamProblems() {
  loading.value = true
  errorMessage.value = ''
  examProblems.value = []
  duplicateSkipped.value = 0

  const uniqueItems = []
  const seenProblemIds = new Set()
  for (const item of props.items) {
    if (!item?.problemId) continue
    if (seenProblemIds.has(item.problemId)) {
      duplicateSkipped.value += 1
      continue
    }
    seenProblemIds.add(item.problemId)
    uniqueItems.push(item)
  }

  if (uniqueItems.length === 0) {
    loading.value = false
    errorMessage.value = '시험지에 담을 문제가 없습니다.'
    return
  }

  try {
    const results = await Promise.allSettled(
      uniqueItems.map((item) => getProblem(item.problemId, true)),
    )

    examProblems.value = uniqueItems.map((item, idx) => {
      const res = results[idx]
      const raw = res.status === 'fulfilled' ? (res.value?.data ?? res.value ?? {}) : {}

      return {
        detailId: item.detailId,
        problemId: item.problemId,
        school: raw.school || '',
        grade: raw.grade || '',
        category: raw.category || item.category || '',
        difficulty: raw.difficulty || '',
        problemType: raw.problemType || '',
        conceptName: raw.conceptName || item.conceptName || '',
        questionText: raw.questionText || item.questionText || '',
        choices: parseChoices(raw.choices ?? raw.choiceList),
        answer: raw.answer ?? item.correctAnswer ?? '',
        solution: raw.solution || '',
        submittedAnswer: item.submittedAnswer || '',
        wrongReason: item.wrongReason || '',
        wrongMemo: item.wrongMemo || '',
      }
    })
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '시험지 문항 상세를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function handlePrint() {
  const prevTitle = document.title
  const d = new Date()
  const ymd = `${d.getFullYear()}${String(d.getMonth() + 1).padStart(2, '0')}${String(d.getDate()).padStart(2, '0')}`

  // 크롬 PDF 저장 시 한글 document.title이 PDF 메타데이터/탭에서 깨지는 현상 방지
  document.title = `ReSolve_WrongNote_Exam_${ymd}`

  const restoreTitle = () => {
    document.title = prevTitle
    window.removeEventListener('afterprint', restoreTitle)
  }
  window.addEventListener('afterprint', restoreTitle)

  window.print()
  setTimeout(restoreTitle, 1500)
}

function handleKeydown(e) {
  if (e.key === 'Escape' && props.open) {
    emit('close')
  }
}

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      document.body.classList.add('exam-print-active')
      window.addEventListener('keydown', handleKeydown)
      loadExamProblems()
    } else {
      document.body.classList.remove('exam-print-active')
      window.removeEventListener('keydown', handleKeydown)
    }
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  document.body.classList.remove('exam-print-active')
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="exam-print-root" role="dialog" aria-modal="true" aria-label="오답 시험지 미리보기">
      <!-- 상단 옵션 툴바 (인쇄 시 자동 숨김) -->
      <header class="exam-toolbar no-print">
        <div class="toolbar-top">
          <div class="toolbar-title-wrap">
            <span class="toolbar-badge">PRINT &amp; PDF</span>
            <h2>나만의 오답 시험지</h2>
            <span v-if="!loading" class="toolbar-count">{{ examProblems.length }}문항</span>
          </div>
          <div class="toolbar-actions">
            <button type="button" class="btn btn-primary btn-print" :disabled="loading || examProblems.length === 0"
              @click="handlePrint">
              인쇄 / PDF 저장
            </button>
            <button type="button" class="btn btn-secondary btn-close" @click="emit('close')">
              닫기
            </button>
          </div>
        </div>

        <div class="toolbar-options">
          <label class="opt-field opt-title">
            <span>시험지 제목</span>
            <input v-model="options.title" type="text" class="input" maxlength="60" />
          </label>

          <label class="opt-field opt-name">
            <span>응시자 이름 (선택)</span>
            <input v-model="options.studentName" type="text" class="input" placeholder="비워두면 공란 출력" maxlength="20" />
          </label>

          <div class="opt-field">
            <span>단 구성</span>
            <div class="seg-group">
              <button type="button" class="seg-btn" :class="{ active: options.columns === 1 }"
                @click="options.columns = 1">
                1단 (여유)
              </button>
              <button type="button" class="seg-btn" :class="{ active: options.columns === 2 }"
                @click="options.columns = 2">
                2단 (시험지)
              </button>
            </div>
          </div>

          <div class="opt-field">
            <span>풀이 여백</span>
            <div class="seg-group">
              <button v-for="sp in [
                { val: 'compact', label: '좁게' },
                { val: 'medium', label: '보통' },
                { val: 'wide', label: '넓게' },
              ]" :key="sp.val" type="button" class="seg-btn" :class="{ active: options.spaceSize === sp.val }"
                @click="options.spaceSize = sp.val">
                {{ sp.label }}
              </button>
            </div>
          </div>

          <div class="opt-checks">
            <label class="check-label">
              <input v-model="options.includeAnswers" type="checkbox" />
              <span>뒷장 정답·해설 포함</span>
            </label>
            <label class="check-label">
              <input v-model="options.includeWrongHint" type="checkbox" />
              <span>내 이전 오답 메모 표시</span>
            </label>
          </div>
        </div>

        <p class="toolbar-tip">
          인쇄 창에서 대상을 <strong>PDF로 저장</strong>으로 선택하고,
          <strong>설정 더보기 → 머리글 및 바닥글</strong> 체크를 해제하면 주소·날짜 없이 깔끔한 A4 시험지로 저장됩니다.
          <span v-if="duplicateSkipped > 0">
            (중복된 원문제 {{ duplicateSkipped }}건은 자동으로 1문항만 수록했습니다.)
          </span>
        </p>
      </header>

      <!-- 미리보기 및 실제 인쇄 영역 -->
      <div class="exam-viewport">
        <div v-if="loading" class="exam-state no-print">
          <div class="spinner" aria-hidden="true"></div>
          <p>문제 본문 · 객관식 보기 · 모범 해설을 불러와 시험지를 조판하고 있어요...</p>
        </div>

        <div v-else-if="errorMessage" class="exam-state no-print">
          <p class="alert alert-error">{{ errorMessage }}</p>
        </div>

        <article v-else class="exam-paper">
          <!-- 시험지 헤더 -->
          <div class="paper-head">
            <div class="paper-brand">
              <span class="paper-kicker">Re:Solve · WRONG-NOTE CLINIC</span>
              <h1 class="paper-title">
                {{ options.title || 'Re:Solve 오답 클리닉 시험지' }}
              </h1>
            </div>

            <table class="meta-table" aria-label="시험지 정보">
              <tbody>
                <tr>
                  <th>응시일</th>
                  <td>{{ todayLabel }}</td>
                  <th>문항 수</th>
                  <td>총 {{ examProblems.length }}문항</td>
                </tr>
                <tr>
                  <th>이름</th>
                  <td>{{ options.studentName || '' }}</td>
                  <th>점수</th>
                  <td class="score-cell">/ {{ examProblems.length }}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- 문제 본문 영역 -->
          <div class="problem-grid" :class="{ 'cols-2': options.columns === 2 }">
            <section v-for="(p, idx) in examProblems" :key="p.problemId" class="exam-problem">
              <div class="prob-head">
                <span class="prob-num">{{ String(idx + 1).padStart(2, '0') }}.</span>
                <div class="prob-tags">
                  <span v-if="p.category" class="ptag">{{ p.category }}</span>
                  <span v-if="p.conceptName" class="ptag ptag-concept">
                    <MathContent :content="p.conceptName" inline />
                  </span>
                  <span v-if="p.difficulty" class="ptag">난이도 {{ p.difficulty }}</span>
                </div>
              </div>

              <div class="prob-question">
                <MathContent :content="p.questionText" mode="html" />
              </div>

              <ol v-if="p.choices.length > 0" class="prob-choices">
                <li v-for="(choice, cIdx) in p.choices" :key="cIdx" class="choice-item">
                  <MathContent :content="choice" mode="html" inline />
                </li>
              </ol>

              <div v-if="options.includeWrongHint && (p.wrongReason || p.wrongMemo)" class="prob-hint">
                <span v-if="p.wrongReason">
                  <strong>이전 오답 원인:</strong> {{ p.wrongReason }}
                </span>
                <span v-if="p.wrongMemo">
                  <strong>메모:</strong> {{ p.wrongMemo }}
                </span>
              </div>

              <div class="solve-space" :class="`space-${options.spaceSize}`">
                <span class="solve-label">풀이 공간</span>
              </div>
            </section>
          </div>

          <!-- 뒷장: 정답 및 모범 해설 -->
          <section v-if="options.includeAnswers" class="answer-sheet">
            <div class="sheet-head">
              <span class="paper-kicker">ANSWER &amp; SOLUTION</span>
              <h2>정답 및 모범 해설</h2>
            </div>

            <!-- 빠른 정답표 -->
            <div class="quick-answer-grid">
              <div v-for="(p, idx) in examProblems" :key="`ans-${p.problemId}`" class="qa-cell">
                <span class="qa-num">{{ String(idx + 1).padStart(2, '0') }}</span>
                <span class="qa-val">
                  <MathContent :content="p.answer || '-'" inline />
                </span>
              </div>
            </div>

            <!-- 문항별 상세 해설 -->
            <div class="solution-list">
              <div v-for="(p, idx) in examProblems" :key="`sol-${p.problemId}`" class="solution-item">
                <div class="sol-head">
                  <strong>{{ String(idx + 1).padStart(2, '0') }}번</strong>
                  <span v-if="p.conceptName" class="sol-concept">
                    <MathContent :content="p.conceptName" inline />
                  </span>
                  <span class="sol-answer">
                    정답:
                    <strong>
                      <MathContent :content="p.answer || '-'" inline />
                    </strong>
                  </span>
                  <span v-if="p.submittedAnswer" class="sol-prev">
                    (이전 제출:
                    <MathContent :content="p.submittedAnswer" inline />)
                  </span>
                </div>

                <div v-if="p.solution" class="sol-body">
                  <MathContent :content="p.solution" mode="html" />
                </div>
                <p v-else class="sol-empty">
                  등록된 모범 해설이 없습니다. Re:Solve AI 튜터로 단계별 풀이를 확인해 보세요.
                </p>
              </div>
            </div>
          </section>
        </article>
      </div>
    </div>
  </Teleport>
</template>

<!-- 전역 인쇄 전용 규칙: 네이티브 @page 여백으로 PDF 타일 깨짐 방지 -->
<style>
@media print {
  @page {
    size: A4 portrait;
    margin: 13mm;
  }

  body.exam-print-active {
    background: #ffffff !important;
    margin: 0 !important;
    padding: 0 !important;
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }

  body.exam-print-active>*:not(.exam-print-root) {
    display: none !important;
  }

  body.exam-print-active>.exam-print-root {
    position: static !important;
    inset: auto !important;
    width: 100% !important;
    height: auto !important;
    background: #ffffff !important;
    overflow: visible !important;
    display: block !important;
  }
}
</style>

<style scoped>
.exam-print-root {
  position: fixed;
  inset: 0;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  background: rgba(15, 23, 42, 0.72);
  backdrop-filter: blur(4px);
}

.exam-toolbar {
  background: #ffffff;
  border-bottom: 1px solid var(--color-border, #e2e8f0);
  padding: 14px 24px 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.08);
}

.toolbar-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.toolbar-title-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
}

.toolbar-title-wrap h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: var(--color-text, #0f172a);
}

.toolbar-badge {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--color-primary-soft, #eef2ff);
  color: var(--color-primary, #4f46e5);
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.05em;
}

.toolbar-count {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-text-sub, #475569);
}

.toolbar-actions {
  display: flex;
  gap: 8px;
}

.toolbar-options {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
}

.opt-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-sub, #475569);
}

.opt-title {
  flex: 1 1 240px;
  max-width: 340px;
}

.opt-name {
  width: 170px;
}

.opt-field .input {
  min-height: 36px;
  padding: 6px 10px;
  font-size: 13.5px;
}

.seg-group {
  display: inline-flex;
  border: 1px solid var(--color-border, #e2e8f0);
  border-radius: 10px;
  overflow: hidden;
  background: #f8fafc;
}

.seg-btn {
  border: none;
  background: transparent;
  padding: 7px 11px;
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--color-text-sub, #475569);
  cursor: pointer;
}

.seg-btn.active {
  background: var(--color-primary, #4f46e5);
  color: #ffffff;
}

.opt-checks {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 36px;
  flex-wrap: wrap;
}

.check-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text, #0f172a);
  cursor: pointer;
}

.toolbar-tip {
  margin: 0;
  font-size: 12.5px;
  color: var(--color-text-muted, #64748b);
}

.exam-viewport {
  flex: 1;
  overflow-y: auto;
  padding: 28px 20px 48px;
}

.exam-state {
  max-width: 520px;
  margin: 60px auto;
  padding: 32px 24px;
  border-radius: 16px;
  background: #ffffff;
  text-align: center;
  color: var(--color-text-sub, #475569);
}

.spinner {
  width: 32px;
  height: 32px;
  margin: 0 auto 12px;
  border: 3px solid #e2e8f0;
  border-top-color: var(--color-primary, #4f46e5);
  border-radius: 50%;
  animation: spin 0.75s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

/* A4 시험지 본체 */
.exam-paper {
  width: 100%;
  max-width: 210mm;
  margin: 0 auto;
  padding: 16mm 15mm;
  background: #ffffff;
  color: #111827;
  border-radius: 8px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.35);
  box-sizing: border-box;
}

.paper-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  padding-bottom: 14px;
  margin-bottom: 20px;
  border-bottom: 2.5px solid #111827;
  flex-wrap: wrap;
}

.paper-kicker {
  display: inline-block;
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: 0.1em;
  color: #4f46e5;
  margin-bottom: 4px;
}

.paper-title {
  margin: 0;
  font-size: 22px;
  font-weight: 900;
  letter-spacing: -0.02em;
  color: #111827;
}

.meta-table {
  border-collapse: collapse;
  font-size: 12px;
  min-width: 250px;
}

.meta-table th,
.meta-table td {
  border: 1px solid #334155;
  padding: 5px 10px;
}

.meta-table th {
  background: #f1f5f9;
  font-weight: 700;
  color: #1e293b;
  white-space: nowrap;
}

.meta-table td {
  min-width: 72px;
  color: #0f172a;
}

.score-cell {
  text-align: right;
  font-weight: 700;
}

.problem-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 20px;
}

.problem-grid.cols-2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 24px;
  row-gap: 20px;
}

.exam-problem {
  break-inside: avoid;
  page-break-inside: avoid;
  padding-bottom: 12px;
  border-bottom: 1px dashed #cbd5e1;
}

.prob-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.prob-num {
  font-size: 16px;
  font-weight: 900;
  color: #111827;
  font-variant-numeric: tabular-nums;
}

.prob-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.ptag {
  padding: 2px 7px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  font-size: 11px;
  font-weight: 600;
  color: #334155;
  background: #f8fafc;
}

.ptag-concept {
  border-color: #c7d2fe;
  background: #eef2ff;
  color: #3730a3;
}

.prob-question {
  font-size: 14px;
  line-height: 1.78;
  color: #111827;
  margin-bottom: 10px;
  padding-bottom: 2px;
  overflow-x: auto;
}

.prob-question :deep(table),
.sol-body :deep(table) {
  max-width: 100%;
  margin: 10px auto;
  border-collapse: collapse;
  font-size: 12.5px;
}

.prob-question :deep(th),
.prob-question :deep(td),
.sol-body :deep(th),
.sol-body :deep(td) {
  padding: 5px 10px;
  border: 1px solid #475569;
}

.prob-choices {
  list-style: none;
  margin: 0 0 10px;
  padding: 0 0 0 4px;
  display: flex;
  flex-direction: column;
  gap: 5px;
  font-size: 13.5px;
  line-height: 1.65;
}

.prob-hint {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  padding: 7px 10px;
  margin-bottom: 10px;
  border-radius: 6px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  font-size: 12px;
  color: #92400e;
}

.solve-space {
  position: relative;
  border: 1px dotted #cbd5e1;
  border-radius: 6px;
  background: #ffffff;
  margin-top: 8px;
}

.solve-label {
  position: absolute;
  top: 5px;
  left: 8px;
  font-size: 10px;
  color: #94a3b8;
  letter-spacing: 0.04em;
}

.space-compact {
  height: 52px;
}

.space-medium {
  height: 108px;
}

.space-wide {
  height: 175px;
}

/* 뒷장 정답 및 해설지 */
.answer-sheet {
  margin-top: 32px;
  padding-top: 18px;
  border-top: 2.5px solid #111827;
}

.sheet-head {
  margin-bottom: 14px;
}

.sheet-head h2 {
  margin: 0;
  font-size: 19px;
  font-weight: 900;
  color: #111827;
}

.quick-answer-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  border-top: 1.5px solid #111827;
  border-left: 1px solid #94a3b8;
  margin-bottom: 22px;
}

.qa-cell {
  display: flex;
  border-right: 1px solid #94a3b8;
  border-bottom: 1px solid #94a3b8;
  font-size: 13px;
}

.qa-num {
  width: 34px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f1f5f9;
  font-weight: 800;
  color: #334155;
  border-right: 1px solid #cbd5e1;
  padding: 6px 4px;
}

.qa-val {
  flex: 1;
  padding: 6px 8px;
  font-weight: 700;
  color: #111827;
  overflow-x: auto;
}

.solution-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.solution-item {
  break-inside: avoid;
  page-break-inside: avoid;
  padding: 12px 14px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #fafafa;
}

.sol-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  font-size: 13.5px;
  color: #111827;
}

.sol-concept {
  padding: 2px 7px;
  border-radius: 4px;
  background: #eef2ff;
  color: #3730a3;
  font-size: 11.5px;
  font-weight: 700;
}

.sol-answer {
  color: #047857;
  font-size: 13px;
}

.sol-prev {
  font-size: 12px;
  color: #64748b;
}

.sol-body {
  font-size: 13px;
  line-height: 1.75;
  color: #1e293b;
  padding-bottom: 2px;
  overflow-x: auto;
}

.sol-empty {
  margin: 0;
  font-size: 12.5px;
  color: #64748b;
}

@media (max-width: 720px) {
  .exam-toolbar {
    padding: 12px 14px;
  }

  .exam-viewport {
    padding: 14px 10px 32px;
  }

  .exam-paper {
    padding: 16px 14px;
  }

  .problem-grid.cols-2 {
    grid-template-columns: 1fr;
  }

  .quick-answer-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media print {
  .no-print {
    display: none !important;
  }

  .exam-viewport {
    padding: 0 !important;
    overflow: visible !important;
  }

  .exam-paper {
    max-width: none !important;
    width: 100% !important;
    margin: 0 !important;
    padding: 0 !important;
    border-radius: 0 !important;
    box-shadow: none !important;
  }

  .problem-grid {
    display: block !important;
  }

  .problem-grid:not(.cols-2) .exam-problem {
    margin-bottom: 18px;
  }

  .problem-grid.cols-2 {
    display: grid !important;
    grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
  }

  .answer-sheet {
    margin-top: 0 !important;
    padding-top: 0 !important;
    border-top: none !important;
    break-before: page;
    page-break-before: always;
  }

  .quick-answer-grid {
    grid-template-columns: repeat(5, minmax(0, 1fr)) !important;
  }

  .prob-question,
  .sol-body,
  .qa-val {
    overflow: visible !important;
  }
}
</style>
