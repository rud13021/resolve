<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getProblem } from '@/api/problem'
import { getWrongNoteDetail, updateWrongNote, verifyWrongNote } from '@/api/wrongNote'
import MathContent from '@/components/common/MathContent.vue'
import ConceptTreePanel from '@/components/study/ConceptTreePanel.vue'
import HandwritingPad from '@/components/study/HandwritingPad.vue'
import { notifyChallengeUpdates } from '@/utils/challenge'
import { getErrorMessage } from '@/utils/error'
import { useMembershipStore } from '@/stores/membership'
import { useToastStore } from '@/stores/toast'

const REASONS = ['개념부족', '계산실수', '문제오독', '시간부족']
const NUM_TO_CIRCLE = { '1': '①', '2': '②', '3': '③', '4': '④', '5': '⑤' }

const route = useRoute()
const detailId = computed(() => Number(route.params.detailId))

const clinic = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const membership = useMembershipStore()
const toast = useToastStore()

// 원인/메모 수정 상태
const editForm = reactive({
  wrongReason: '',
  wrongMemo: '',
  resolved: false,
})
const saving = ref(false)
const saveMessage = ref('')
const saveError = ref('') // 저장 실패. 불러오기 실패(errorMessage)와 나눈다

// 쌍둥이 극복 인증 & 연습장 상태
const selectedTwinId = ref(null)
const twinDetail = ref(null)
const twinLoading = ref(false)
const twinAnswer = ref('')
const twinStartedAt = ref(Date.now())
const showTwinPad = ref(false)
const twinPadRef = ref(null)
const verifying = ref(false)
const verifyResult = ref(null)
const verifyError = ref('')

function parseChoices(raw) {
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
}

function normalizeChoiceSymbol(raw) {
  const trimmed = String(raw ?? '')
    .trim()
    .replace(/번$/, '')
  return NUM_TO_CIRCLE[trimmed] || trimmed
}

const originChoices = computed(() => parseChoices(clinic.value?.choices))
const twinChoices = computed(() => parseChoices(twinDetail.value?.choices))

const normalizedCorrectSymbol = computed(() =>
  normalizeChoiceSymbol(clinic.value?.wrongNote?.correctAnswer),
)
const normalizedMineSymbol = computed(() =>
  normalizeChoiceSymbol(clinic.value?.wrongNote?.submittedAnswer),
)

function isOriginCorrectChoice(symbol) {
  return symbol === normalizedCorrectSymbol.value
}

function isOriginMineWrongChoice(symbol) {
  return symbol === normalizedMineSymbol.value && symbol !== normalizedCorrectSymbol.value
}

const hasMetaSaved = computed(() => Boolean(editForm.wrongReason || editForm.wrongMemo.trim()))

async function fetchClinic() {
  loading.value = true
  errorMessage.value = ''
  saveMessage.value = ''
  saveError.value = ''
  selectedTwinId.value = null
  twinDetail.value = null
  twinAnswer.value = ''
  showTwinPad.value = false
  twinPadRef.value?.clearCanvas()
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
  saveError.value = ''
  try {
    await updateWrongNote(detailId.value, {
      // '' = 지움, null = 바꾸지 않음 (ProfileTab 과 같은 규칙)
      wrongReason: editForm.wrongReason,
      wrongMemo: editForm.wrongMemo,
      resolved: editForm.resolved,
    })
    clinic.value.wrongNote.wrongReason = editForm.wrongReason
    clinic.value.wrongNote.wrongMemo = editForm.wrongMemo
    clinic.value.wrongNote.resolved = editForm.resolved
    saveMessage.value = '오답 원인과 회고 메모가 저장되었습니다.'
  } catch (error) {
    saveError.value = getErrorMessage(error, '저장에 실패했어요.')
  } finally {
    saving.value = false
  }
}

async function selectTwin(problemId) {
  selectedTwinId.value = problemId
  twinAnswer.value = ''
  verifyResult.value = null
  verifyError.value = ''
  twinPadRef.value?.clearCanvas()
  twinLoading.value = true
  try {
    const { data } = await getProblem(problemId, false)
    if (selectedTwinId.value !== problemId) return
    twinDetail.value = data
    twinStartedAt.value = Date.now()
  } catch {
    if (selectedTwinId.value === problemId) twinDetail.value = null
  } finally {
    if (selectedTwinId.value === problemId) twinLoading.value = false
  }
}

async function handleVerify() {
  verifyError.value = ''
  if (!selectedTwinId.value) return
  if (!twinAnswer.value.trim()) {
    verifyError.value = '쌍둥이 문제의 답안을 선택하거나 입력해 주세요.'
    return
  }

  const elapsedSeconds = Math.max(1, Math.round((Date.now() - twinStartedAt.value) / 1000))
  verifying.value = true
  try {
    const { data } = await verifyWrongNote(detailId.value, {
      twinProblemId: selectedTwinId.value,
      submittedAnswer: twinAnswer.value.trim(),
      solvedSeconds: elapsedSeconds,
    })
    verifyResult.value = data
    notifyChallengeUpdates(data.challengeUpdates)
    const hasMilestone = (data?.challengeUpdates ?? []).some(
      (u) => u.newlyCompleted || u.newTier === 'GOLD',
    )
    if (hasMilestone) {
      const wasLoaded = membership.loaded
      const prevCredits = membership.aiCredits
      const updated = await membership.fetchStatus()
      const gained = wasLoaded && updated ? updated.aiCredits - prevCredits : 0
      if (gained > 0) {
        toast.show(`공식 챌린지 달성 보상으로 AI 크레딧 +${gained}회가 적립되었어요! 🪙`, {
          type: 'celebrate',
        })
      }
    }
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
      <RouterLink :to="{ name: 'wrong-notes' }" class="back-link">
        <span aria-hidden="true">←</span>
        오답노트 목록으로
      </RouterLink>
    </div>

    <!-- 초기 로딩 스켈레톤 -->
    <div v-if="loading" class="card">
      <div class="skeleton" style="height: 24px; width: 45%; margin-bottom: 14px"></div>
      <div class="skeleton" style="height: 96px; width: 100%; margin-bottom: 14px"></div>
      <div class="skeleton" style="height: 44px; width: 65%"></div>
    </div>

    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="clinic">
      <!-- 상단 처방전 진행 스텝 바 -->
      <div class="prescription-banner" :class="{ 'is-graduated': clinic.wrongNote.resolved }">
        <div class="banner-head">
          <div>
            <span class="banner-kicker">WRONG-NOTE CLINIC</span>
            <h1 class="banner-title">오답 클리닉 처방전</h1>
          </div>
          <span class="status-badge" :class="clinic.wrongNote.resolved ? 'sb-ok' : 'sb-warn'">
            {{ clinic.wrongNote.resolved ? '극복 졸업 완료' : '미극복 오답' }}
          </span>
        </div>

        <ol class="step-strip">
          <li class="step-pill" :class="{ done: hasMetaSaved }">
            <span class="step-num">1</span>
            <span>원인 · 메모 기록</span>
          </li>
          <li class="step-pill" :class="{ done: Boolean(clinic.prerequisiteTree?.length) }">
            <span class="step-num">2</span>
            <span>선수 개념 · 징검다리</span>
          </li>
          <li class="step-pill" :class="{ done: clinic.wrongNote.resolved }">
            <span class="step-num">3</span>
            <span>쌍둥이 극복 졸업</span>
          </li>
        </ol>
      </div>

      <!-- 1. 오답 원문제 요약 -->
      <article class="card">
        <div class="head-row">
          <div class="tags">
            <span class="pill pill-cat">{{ clinic.wrongNote.category }}</span>
            <span class="pill pill-concept">
              <MathContent :content="clinic.wrongNote.conceptName" inline />
            </span>
          </div>
          <div class="ai-direct-links">
            <RouterLink :to="{
              name: 'problem-solve',
              params: { problemId: clinic.wrongNote.problemId },
              query: { tab: 'tutor' },
            }" class="btn btn-secondary btn-sm">
              AI 튜터 질문 →
            </RouterLink>
            <RouterLink :to="{
              name: 'problem-solve',
              params: { problemId: clinic.wrongNote.problemId },
              query: { tab: 'vision', mode: 'pad' },
            }" class="btn btn-ai-soft btn-sm">
              손글씨 첨삭 →
            </RouterLink>
          </div>
        </div>

        <div class="question-box">
          <MathContent :content="clinic.wrongNote.questionText" mode="html" />

          <ul v-if="originChoices.length > 0" class="origin-choices-list">
            <li v-for="c in originChoices" :key="c.symbol" class="origin-choice-item" :class="{
              'oc-correct': isOriginCorrectChoice(c.symbol),
              'oc-mine-wrong': isOriginMineWrongChoice(c.symbol),
            }">
              <span class="oc-symbol">{{ c.symbol }}</span>
              <MathContent :content="c.text" class="oc-text" />
              <span v-if="isOriginCorrectChoice(c.symbol)" class="oc-badge oc-badge-ok">정답</span>
              <span v-else-if="isOriginMineWrongChoice(c.symbol)" class="oc-badge oc-badge-mine">
                내 답안
              </span>
            </li>
          </ul>
          <MathContent v-else-if="clinic.choices" :content="clinic.choices" class="choices-line" />
        </div>

        <div class="answer-compare">
          <div class="ans-box ans-mine">
            <span class="ans-label">내 제출 답안</span>
            <strong class="wrong-ans">
              <MathContent :content="clinic.wrongNote.submittedAnswer" inline />
            </strong>
          </div>
          <div class="ans-box ans-right">
            <span class="ans-label">정답</span>
            <strong class="right-ans">
              <MathContent :content="clinic.wrongNote.correctAnswer" inline />
            </strong>
          </div>
        </div>

        <details v-if="clinic.solution" class="solution-toggle">
          <summary>모범 해설 펼쳐보기</summary>
          <div class="solution-body">
            <MathContent :content="clinic.solution" mode="html" />
          </div>
        </details>
      </article>

      <!-- 2. 오답 원인 태그 & 메모 기록 -->
      <article class="card">
        <div class="section-head-row">
          <span class="step-chip">STEP 01</span>
          <h2 class="section-title">오답 원인 태깅 &amp; 회고 메모</h2>
        </div>

        <div class="reason-chips">
          <button v-for="r in REASONS" :key="r" type="button" class="reason-chip"
            :class="{ active: editForm.wrongReason === r }"
            @click="editForm.wrongReason = editForm.wrongReason === r ? '' : r">
            {{ r }}
          </button>
        </div>

        <textarea v-model="editForm.wrongMemo" class="input textarea" rows="3"
          placeholder="왜 틀렸는지, 다음에 같은 유형을 만났을 때 확인할 포인트를 적어두세요."></textarea>

        <p v-if="saveError" class="alert alert-error" role="alert">{{ saveError }}</p>

        <div class="save-bar">
          <span v-if="saveMessage" class="save-ok" role="status">{{ saveMessage }}</span>
          <button type="button" class="btn btn-primary btn-sm save-btn" :disabled="saving" @click="handleSaveMeta">
            {{ saving ? '저장 중…' : '원인 · 메모 저장' }}
          </button>
        </div>
      </article>

      <!-- 3. 선수 개념 구멍 지도 & 징검다리 문제 -->
      <article class="card">
        <div class="section-head-row">
          <span class="step-chip chip-ai">STEP 02</span>
          <h2 class="section-title">선수 개념 구멍 진단 &amp; 징검다리 연습</h2>
        </div>

        <ConceptTreePanel :nodes="clinic.prerequisiteTree" />

        <div v-if="clinic.steppingStoneProblems?.length" class="stepping-box">
          <h3 class="sub-title">선수 개념 징검다리 문제 (가볍게 워밍업)</h3>
          <div class="stepping-grid">
            <RouterLink v-for="p in clinic.steppingStoneProblems" :key="p.problemId"
              :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="step-link">
              <span class="step-badge">{{ p.difficulty }}</span>
              <span class="step-name">
                <span class="step-id">#{{ p.problemId }}</span>
                <MathContent :content="p.conceptName" inline />
              </span>
              <span class="step-go">풀기 →</span>
            </RouterLink>
          </div>
        </div>
      </article>

      <!-- 4. 쌍둥이 극복 졸업 인증 -->
      <article class="card verify-card" :class="{ 'verify-graduated': clinic.wrongNote.resolved }">
        <div class="verify-head-row">
          <div class="section-head-row verify-title-group">
            <span class="step-chip chip-emerald">STEP 03</span>
            <h2 class="section-title">쌍둥이 문제 극복 졸업 인증</h2>
          </div>

          <button v-if="clinic.twinProblems?.length" type="button" class="pad-toggle-btn"
            :class="{ active: showTwinPad }" @click="showTwinPad = !showTwinPad">
            {{ showTwinPad ? '✏️ 연습장 접기' : '✏️ 풀이 연습장 열기' }}
          </button>
        </div>

        <p class="section-sub">
          동일 개념의 쌍둥이 문제를 맞히면 이 오답 항목이 자동으로 <strong>극복 완료</strong>로 졸업 처리됩니다.
        </p>

        <p v-if="!clinic.twinProblems?.length" class="empty-sm">등록된 쌍둥이 문제가 없습니다.</p>

        <template v-else>
          <div class="twin-tabs">
            <button v-for="(t, idx) in clinic.twinProblems" :key="t.problemId" type="button" class="twin-tab"
              :class="{ active: selectedTwinId === t.problemId }" @click="selectTwin(t.problemId)">
              쌍둥이 {{ idx + 1 }} (#{{ t.problemId }} · {{ t.difficulty }})
            </button>
          </div>

          <div v-if="twinLoading" class="twin-skeleton">
            <div class="skeleton" style="height: 84px; width: 100%; margin-bottom: 12px"></div>
            <div class="choices-grid">
              <div v-for="n in 4" :key="n" class="skeleton" style="height: 48px"></div>
            </div>
          </div>

          <div v-else-if="twinDetail" class="twin-workspace">
            <div class="question-box">
              <MathContent :content="twinDetail.questionText" mode="html" />
            </div>

            <!-- 접이식 웹 손글씨 연습장 (v-show로 열고 닫을 때 필기 유지) -->
            <div v-show="showTwinPad" class="twin-pad-wrap">
              <HandwritingPad ref="twinPadRef" :disabled="verifying" />
            </div>

            <div v-if="twinChoices.length > 0" class="choices-grid">
              <button v-for="c in twinChoices" :key="c.symbol" type="button" class="choice-btn"
                :class="{ selected: twinAnswer === c.symbol }" @click="twinAnswer = c.symbol">
                <span class="choice-symbol">{{ c.symbol }}</span>
                <MathContent :content="c.text" class="choice-text" />
              </button>
            </div>
            <div v-else class="subjective-wrap">
              <MathContent v-if="twinDetail.choices" :content="twinDetail.choices" class="raw-choices" />
              <input v-model="twinAnswer" type="text" class="input" placeholder="쌍둥이 문제 답안을 입력하세요"
                @keyup.enter="!verifying && handleVerify()" />
            </div>

            <p v-if="verifyError" class="alert alert-error" role="alert">{{ verifyError }}</p>

            <div class="verify-actions">
              <button type="button" class="btn btn-primary verify-btn" :disabled="verifying" @click="handleVerify">
                {{ verifying ? '채점 및 극복 인증 중…' : '쌍둥이 답안 제출 · 극복 인증' }}
              </button>
            </div>

            <div v-if="verifyResult" class="verify-result" :class="verifyResult.correct ? 'vr-ok' : 'vr-fail'">
              <strong class="vr-title">{{ verifyResult.message }}</strong>
              <p class="vr-meta">
                제출:
                <strong>
                  <MathContent :content="verifyResult.submittedAnswer" inline />
                </strong>
                <template v-if="verifyResult.correctAnswer">
                  · 정답:
                  <strong>
                    <MathContent :content="verifyResult.correctAnswer" inline />
                  </strong>
                </template>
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
  gap: 18px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 600;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.back-link:hover {
  background: var(--color-surface);
  color: var(--color-primary);
}

/* ───── 상단 처방전 배너 ───── */
.prescription-banner {
  padding: 22px 24px;
  border: 1px solid var(--color-primary-border);
  border-radius: 18px;
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 100%);
  box-shadow: var(--shadow-xs);
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.prescription-banner.is-graduated {
  border-color: #a7f3d0;
  background: linear-gradient(135deg, #ffffff 0%, #ecfdf5 100%);
}

.banner-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.banner-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-primary);
  margin-bottom: 4px;
}

.prescription-banner.is-graduated .banner-kicker {
  color: var(--color-success);
}

.banner-title {
  margin: 0;
  font-size: 23px;
  font-weight: 800;
}

.status-badge {
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}

.sb-ok {
  background: var(--color-success);
  color: #ffffff;
}

.sb-warn {
  background: var(--color-danger-bg);
  color: var(--color-danger);
  border: 1px solid #fecaca;
}

.step-strip {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.step-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: rgba(255, 255, 255, 0.86);
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.step-pill.done {
  border-color: #a7f3d0;
  background: #ffffff;
  color: var(--color-text);
}

.step-num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  color: var(--color-text-sub);
  font-size: 12px;
  font-weight: 800;
  flex-shrink: 0;
}

.step-pill.done .step-num {
  background: var(--color-success);
  color: #ffffff;
}

/* ───── 원문제 카드 ───── */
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
  gap: 7px;
}

.ai-direct-links {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.btn-ai-soft {
  border: 1px solid #ddd6fe;
  background: #f5f3ff;
  color: var(--color-ai, #6d28d9);
}

.btn-ai-soft:hover {
  background: #ede9fe;
}

.pill {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.pill-cat {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.pill-concept {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.question-box {
  padding: 20px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
  margin-bottom: 14px;
  line-height: 1.75;
  overflow-x: auto;
}

.origin-choices-list {
  margin: 14px 0 0;
  padding: 14px 0 0;
  border-top: 1px solid var(--color-border);
  list-style: none;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.origin-choice-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  font-size: 14px;
}

.origin-choice-item.oc-correct {
  border-color: #6ee7b7;
  background: #ecfdf5;
}

.origin-choice-item.oc-mine-wrong {
  border-color: #fca5a5;
  background: #fef2f2;
}

.oc-symbol {
  font-size: 16px;
  font-weight: 800;
  color: var(--color-primary);
  flex-shrink: 0;
}

.oc-correct .oc-symbol {
  color: var(--color-success);
}

.oc-mine-wrong .oc-symbol {
  color: var(--color-danger);
}

.oc-text {
  flex: 1;
  min-width: 0;
  overflow-x: auto;
}

.oc-badge {
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}

.oc-badge-ok {
  background: var(--color-success);
  color: #ffffff;
}

.oc-badge-mine {
  background: var(--color-danger);
  color: #ffffff;
}

.choices-line {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
  font-size: 14px;
}

.answer-compare {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
}

.ans-box {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid transparent;
}

.ans-mine {
  background: var(--color-danger-bg);
  border-color: #fecaca;
}

.ans-right {
  background: var(--color-success-bg);
  border-color: #a7f3d0;
}

.ans-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.wrong-ans {
  font-size: 16px;
  color: var(--color-danger);
}

.right-ans {
  font-size: 16px;
  color: var(--color-success);
}

.solution-toggle summary {
  cursor: pointer;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
  padding: 4px 0;
}

.solution-body {
  margin-top: 10px;
  padding: 16px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  overflow-x: auto;
}

/* ───── 단계 공통 헤더 ───── */
.section-head-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.step-chip {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.chip-ai {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.chip-emerald {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.section-title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
}

.section-sub {
  margin: 0 0 16px;
  font-size: 14px;
  color: var(--color-text-sub);
}

/* ───── 1단계 원인 · 메모 ───── */
.reason-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 14px;
}

.reason-chip {
  min-height: 40px;
  padding: 7px 16px;
  border: 1.5px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease,
    color 0.15s ease;
}

.reason-chip:hover {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
}

.reason-chip.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.textarea {
  height: auto;
  min-height: 92px;
  padding: 12px 14px;
  resize: vertical;
  margin-bottom: 12px;
  line-height: 1.65;
}

.save-bar {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.save-ok {
  font-size: 13.5px;
  color: var(--color-success);
  font-weight: 700;
}

/* ───── 2단계 징검다리 ───── */
.stepping-box {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px solid var(--color-border);
}

.sub-title {
  margin: 0 0 10px;
  font-size: 15px;
  font-weight: 800;
}

.stepping-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(230px, 1fr));
  gap: 10px;
}

.step-link {
  display: flex;
  align-items: center;
  gap: 9px;
  min-height: 46px;
  padding: 10px 14px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
  color: var(--color-text);
  font-size: 13.5px;
  transition:
    border-color 0.15s ease,
    transform 0.12s ease;
}

.step-link:hover {
  border-color: var(--color-primary);
  transform: translateX(2px);
}

.step-badge {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--color-success-bg);
  color: var(--color-success);
  font-size: 11px;
  font-weight: 800;
  flex-shrink: 0;
}

.step-id {
  color: var(--color-text-muted);
  font-weight: 700;
  margin-right: 4px;
}

.step-name {
  flex: 1;
  min-width: 0;
}

.step-go {
  color: var(--color-primary);
  font-weight: 700;
  white-space: nowrap;
}

/* ───── 3단계 쌍둥이 극복 ───── */
.verify-card {
  border-color: var(--color-primary-border);
}

.verify-card.verify-graduated {
  border-color: #a7f3d0;
}

.verify-head-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.verify-title-group {
  margin-bottom: 0;
}

.pad-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 36px;
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid #ddd6fe;
  background: #f5f3ff;
  color: var(--color-ai, #6d28d9);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.pad-toggle-btn:hover,
.pad-toggle-btn.active {
  border-color: var(--color-ai, #6d28d9);
  background: var(--color-ai, #6d28d9);
  color: #ffffff;
}

.twin-pad-wrap {
  margin-bottom: 16px;
  padding: 12px;
  border: 1px solid #ddd6fe;
  border-radius: 14px;
  background: #fbfaff;
}

.twin-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.twin-tab {
  min-height: 38px;
  padding: 7px 14px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease,
    color 0.15s ease;
}

.twin-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.choices-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 16px;
}

.choice-btn {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 52px;
  padding: 12px 14px;
  border: 1.5px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-surface);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}

.choice-btn:hover {
  border-color: var(--color-primary-border);
}

.choice-btn.selected {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  box-shadow: 0 0 0 3px rgba(47, 84, 235, 0.12);
}

.choice-symbol {
  font-size: 18px;
  font-weight: 800;
  color: var(--color-primary);
  flex-shrink: 0;
}

.choice-text {
  min-width: 0;
  overflow-x: auto;
}

.subjective-wrap {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 16px;
}

.raw-choices {
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-bg);
  font-size: 14px;
}

.verify-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 14px;
}

.verify-result {
  padding: 18px;
  border-radius: 14px;
  border: 1px solid;
}

.vr-ok {
  border-color: #a7f3d0;
  background: #f0fdf7;
}

.vr-fail {
  border-color: #fecaca;
  background: #fef2f2;
}

.vr-title {
  display: block;
  font-size: 16px;
}

.vr-meta {
  margin: 6px 0 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.empty-sm {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.btn-sm {
  min-height: 38px;
  padding: 0 14px;
  font-size: 13.5px;
}

/* ───── 모바일 최적화 ───── */
@media (max-width: 720px) {
  .prescription-banner {
    padding: 18px 16px;
  }

  .banner-title {
    font-size: 20px;
  }

  .step-strip {
    grid-template-columns: 1fr;
  }

  .ai-direct-links {
    width: 100%;
  }

  .ai-direct-links .btn {
    flex: 1;
  }

  .question-box {
    padding: 16px 14px;
  }

  .origin-choices-list,
  .choices-grid {
    grid-template-columns: 1fr;
  }

  .save-btn,
  .verify-btn,
  .pad-toggle-btn {
    width: 100%;
    justify-content: center;
  }
}
</style>
