<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getProblem } from '@/api/problem'
import { getWrongNoteDetail, updateWrongNote, verifyWrongNote } from '@/api/wrongNote'
import MathContent from '@/components/common/MathContent.vue'
import ConceptTreePanel from '@/components/study/ConceptTreePanel.vue'
import { getErrorMessage } from '@/utils/error'

const REASONS = ['개념부족', '계산실수', '문제오독', '시간부족']

const route = useRoute()
const detailId = computed(() => Number(route.params.detailId))

const clinic = ref(null)
const loading = ref(true)
const errorMessage = ref('')

// 원인/메모 수정 상태
const editForm = reactive({
  wrongReason: '',
  wrongMemo: '',
  resolved: false,
})
const saving = ref(false)
const saveMessage = ref('')

// 쌍둥이 극복 인증 상태
const selectedTwinId = ref(null)
const twinDetail = ref(null)
const twinLoading = ref(false)
const twinAnswer = ref('')
const verifying = ref(false)
const verifyResult = ref(null)
const verifyError = ref('')

const twinChoices = computed(() => {
  const raw = twinDetail.value?.choices
  if (!raw) return []
  const matches = [...raw.matchAll(/([①②③④⑤])\s*([\s\S]*?)(?=(?:\s*\/\s*)?[①②③④⑤]|$)/g)]
  if (matches.length >= 2) {
    const seen = new Set()
    return matches
      .map((m) => ({ symbol: m[1], text: m[2].replace(/\s*\/\s*$/, '').trim() }))
      .filter((c) => {
        if (seen.has(c.symbol)) return false
        seen.add(c.symbol)
        return true
      })
  }
  return []
})

async function fetchClinic() {
  loading.value = true
  errorMessage.value = ''
  verifyResult.value = null
  verifyError.value = ''
  try {
    const { data } = await getWrongNoteDetail(detailId.value)
    clinic.value = data
    editForm.wrongReason = data.wrongNote.wrongReason || ''
    editForm.wrongMemo = data.wrongNote.wrongMemo || ''
    editForm.resolved = Boolean(data.wrongNote.resolved)

    const firstTwin = data.twinProblems?.[0]
    if (firstTwin) {
      selectTwin(firstTwin.problemId)
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '오답 클리닉 정보를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

async function handleSaveMeta() {
  saving.value = true
  saveMessage.value = ''
  errorMessage.value = ''
  try {
    await updateWrongNote(detailId.value, {
      wrongReason: editForm.wrongReason || null,
      wrongMemo: editForm.wrongMemo,
      resolved: editForm.resolved,
    })
    clinic.value.wrongNote.wrongReason = editForm.wrongReason
    clinic.value.wrongNote.wrongMemo = editForm.wrongMemo
    clinic.value.wrongNote.resolved = editForm.resolved
    saveMessage.value = '오답 원인과 메모가 저장되었습니다.'
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '저장에 실패했어요.')
  } finally {
    saving.value = false
  }
}

async function selectTwin(problemId) {
  selectedTwinId.value = problemId
  twinAnswer.value = ''
  verifyResult.value = null
  verifyError.value = ''
  twinLoading.value = true
  try {
    const { data } = await getProblem(problemId, false)
    twinDetail.value = data
  } catch {
    twinDetail.value = null
  } finally {
    twinLoading.value = false
  }
}

async function handleVerify() {
  verifyError.value = ''
  if (!selectedTwinId.value) return
  if (!twinAnswer.value.trim()) {
    verifyError.value = '쌍둥이 문제의 답안을 선택하거나 입력해 주세요.'
    return
  }
  verifying.value = true
  try {
    const { data } = await verifyWrongNote(detailId.value, {
      twinProblemId: selectedTwinId.value,
      submittedAnswer: twinAnswer.value.trim(),
      solvedSeconds: 60,
    })
    verifyResult.value = data
    if (data.resolved) {
      clinic.value.wrongNote.resolved = true
      editForm.resolved = true
    }
  } catch (error) {
    verifyError.value = getErrorMessage(error, '극복 인증 요청에 실패했어요.')
  } finally {
    verifying.value = false
  }
}

watch(detailId, fetchClinic, { immediate: true })
</script>

<template>
  <section class="clinic-page">
    <div class="top-nav">
      <RouterLink :to="{ name: 'wrong-notes' }" class="back-link">← 오답노트 목록으로</RouterLink>
    </div>

    <p v-if="loading" class="state-box">오답 클리닉 처방전을 준비하는 중…</p>
    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="clinic">
      <!-- 1. 오답 원문제 요약 -->
      <article class="card">
        <div class="head-row">
          <div class="tags">
            <span class="pill" :class="clinic.wrongNote.resolved ? 'pill-ok' : 'pill-warn'">
              {{ clinic.wrongNote.resolved ? '극복 완료' : '미극복 오답' }}
            </span>
            <span class="pill pill-cat">{{ clinic.wrongNote.category }}</span>
            <span class="pill pill-concept">
              <MathContent :content="clinic.wrongNote.conceptName" inline />
            </span>
          </div>
          <RouterLink :to="{ name: 'problem-solve', params: { problemId: clinic.wrongNote.problemId } }"
            class="btn btn-secondary btn-sm">
            AI 튜터 / Vision 첨삭 열기
          </RouterLink>
        </div>

        <div class="question-box">
          <MathContent :content="clinic.wrongNote.questionText" mode="html" />
          <MathContent v-if="clinic.choices" :content="clinic.choices" class="choices-line" />
        </div>

        <div class="answer-summary">
          <span>
            내 제출 답안:
            <strong class="wrong-ans">
              <MathContent :content="clinic.wrongNote.submittedAnswer" inline />
            </strong>
          </span>
          <span>
            정답:
            <strong class="right-ans">
              <MathContent :content="clinic.wrongNote.correctAnswer" inline />
            </strong>
          </span>
        </div>

        <details v-if="clinic.solution" class="solution-toggle">
          <summary>모범 해설 보기</summary>
          <div class="solution-body">
            <MathContent :content="clinic.solution" mode="html" />
          </div>
        </details>
      </article>

      <!-- 2. 오답 원인 태그 & 메모 기록 -->
      <article class="card">
        <h2 class="section-title">1단계 · 오답 원인 태깅 & 회고 메모</h2>
        <div class="reason-chips">
          <button v-for="r in REASONS" :key="r" type="button" class="reason-chip"
            :class="{ active: editForm.wrongReason === r }"
            @click="editForm.wrongReason = editForm.wrongReason === r ? '' : r">
            {{ r }}
          </button>
        </div>
        <textarea v-model="editForm.wrongMemo" class="input textarea" rows="3"
          placeholder="왜 틀렸는지, 다음에 주의할 포인트를 간단히 적어두세요."></textarea>
        <div class="save-bar">
          <span v-if="saveMessage" class="save-ok">{{ saveMessage }}</span>
          <button type="button" class="btn btn-primary btn-sm" :disabled="saving" @click="handleSaveMeta">
            {{ saving ? '저장 중…' : '원인 · 메모 저장' }}
          </button>
        </div>
      </article>

      <!-- 3. 선수 개념 구멍 지도 & 징검다리 문제 -->
      <article class="card">
        <h2 class="section-title">2단계 · 선수 개념 구멍 진단 & 징검다리 연습</h2>
        <ConceptTreePanel :nodes="clinic.prerequisiteTree" />

        <div v-if="clinic.steppingStoneProblems?.length" class="stepping-box">
          <h3 class="sub-title">선수 개념 징검다리 문제 (가볍게 워밍업)</h3>
          <div class="stepping-grid">
            <RouterLink v-for="p in clinic.steppingStoneProblems" :key="p.problemId"
              :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="step-link">
              <span class="step-badge">{{ p.difficulty }}</span>
              <span class="step-name">
                #{{ p.problemId }}
                <MathContent :content="p.conceptName" inline />
              </span>
              <span class="step-go">풀기 →</span>
            </RouterLink>
          </div>
        </div>
      </article>

      <!-- 4. 쌍둥이 극복 졸업 인증 -->
      <article class="card verify-card">
        <h2 class="section-title">3단계 · 쌍둥이 문제 극복 졸업 인증</h2>
        <p class="section-sub">
          동일 개념의 쌍둥이 문제를 맞히면 이 오답 항목이 자동으로 <strong>극복 완료</strong> 처리됩니다.
        </p>

        <p v-if="!clinic.twinProblems?.length" class="empty-sm">등록된 쌍둥이 문제가 없습니다.</p>

        <template v-else>
          <div class="twin-tabs">
            <button v-for="(t, idx) in clinic.twinProblems" :key="t.problemId" type="button" class="twin-tab"
              :class="{ active: selectedTwinId === t.problemId }" @click="selectTwin(t.problemId)">
              쌍둥이 {{ idx + 1 }} (#{{ t.problemId }} · {{ t.difficulty }})
            </button>
          </div>

          <p v-if="twinLoading" class="empty-sm">쌍둥이 문제를 불러오는 중…</p>

          <div v-else-if="twinDetail" class="twin-workspace">
            <div class="question-box">
              <MathContent :content="twinDetail.questionText" mode="html" />
            </div>

            <div v-if="twinChoices.length > 0" class="choices-grid">
              <button v-for="c in twinChoices" :key="c.symbol" type="button" class="choice-btn"
                :class="{ selected: twinAnswer === c.symbol }" @click="twinAnswer = c.symbol">
                <span class="choice-symbol">{{ c.symbol }}</span>
                <MathContent :content="c.text" />
              </button>
            </div>
            <div v-else class="subjective-wrap">
              <MathContent v-if="twinDetail.choices" :content="twinDetail.choices" />
              <input v-model="twinAnswer" type="text" class="input" placeholder="쌍둥이 문제 답안을 입력하세요" />
            </div>

            <p v-if="verifyError" class="alert alert-error" role="alert">{{ verifyError }}</p>

            <div class="verify-actions">
              <button type="button" class="btn btn-primary" :disabled="verifying" @click="handleVerify">
                {{ verifying ? '채점 및 인증 중…' : '쌍둥이 답안 제출 · 극복 인증' }}
              </button>
            </div>

            <div v-if="verifyResult" class="verify-result" :class="verifyResult.correct ? 'vr-ok' : 'vr-fail'">
              <strong>{{ verifyResult.message }}</strong>
              <p class="vr-meta">
                제출:
                <MathContent :content="verifyResult.submittedAnswer" inline /> ·
                정답:
                <MathContent :content="verifyResult.correctAnswer" inline />
              </p>
              <div v-if="verifyResult.solution" class="solution-body">
                <MathContent :content="verifyResult.solution" mode="html" />
              </div>
            </div>
          </div>
        </template>
      </article>
    </template>
  </section>
</template>

<style scoped>
.clinic-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.back-link {
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
  text-decoration: none;
}

.back-link:hover {
  color: var(--color-primary);
}

.state-box {
  padding: 48px;
  text-align: center;
  color: var(--color-text-sub);
}

.card {
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.pill {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.pill-ok {
  background: #ebfbee;
  color: #2b8a3e;
}

.pill-warn {
  background: #fff5f5;
  color: #c92a2a;
}

.pill-cat {
  background: #e7f5ff;
  color: #1971c2;
}

.pill-concept {
  background: #f3f0ff;
  color: #6741d9;
}

.question-box {
  padding: 16px;
  border-radius: var(--radius);
  background: var(--color-bg);
  margin-bottom: 12px;
}

.choices-line {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--color-border);
  font-size: 14px;
}

.answer-summary {
  display: flex;
  gap: 20px;
  font-size: 14px;
  margin-bottom: 10px;
}

.wrong-ans {
  color: #c92a2a;
}

.right-ans {
  color: #2b8a3e;
}

.solution-toggle summary {
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
}

.solution-body {
  margin-top: 10px;
  padding: 14px;
  border-radius: var(--radius);
  background: var(--color-bg);
}

.section-title {
  margin: 0 0 10px;
  font-size: 18px;
}

.section-sub {
  margin: 0 0 14px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.reason-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.reason-chip {
  padding: 6px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.reason-chip.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.textarea {
  height: auto;
  padding: 10px 12px;
  resize: vertical;
  margin-bottom: 10px;
}

.save-bar {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 12px;
}

.save-ok {
  font-size: 13px;
  color: #2b8a3e;
  font-weight: 600;
}

.stepping-box {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.sub-title {
  margin: 0 0 10px;
  font-size: 15px;
}

.stepping-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 10px;
}

.step-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  color: var(--color-text);
  text-decoration: none;
  font-size: 13px;
}

.step-link:hover {
  border-color: var(--color-primary);
}

.step-badge {
  padding: 2px 7px;
  border-radius: 999px;
  background: #ebfbee;
  color: #2b8a3e;
  font-size: 11px;
  font-weight: 700;
}

.step-name {
  flex: 1;
}

.step-go {
  color: var(--color-primary);
  font-weight: 700;
}

.twin-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.twin-tab {
  padding: 7px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.twin-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.choices-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 10px;
  margin-bottom: 14px;
}

.choice-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1.5px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.choice-btn.selected {
  border-color: var(--color-primary);
  background: #eef4ff;
}

.choice-symbol {
  font-weight: 700;
  color: var(--color-primary);
}

.subjective-wrap {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 14px;
}

.verify-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 12px;
}

.verify-result {
  padding: 16px;
  border-radius: var(--radius);
  border: 1px solid;
}

.vr-ok {
  border-color: #8ce99a;
  background: #f4fce3;
}

.vr-fail {
  border-color: #ffa8a8;
  background: #fff5f5;
}

.vr-meta {
  margin: 6px 0 0;
  font-size: 13px;
}

.empty-sm {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
}
</style>
