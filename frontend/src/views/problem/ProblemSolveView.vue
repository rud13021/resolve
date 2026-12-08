<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getCoachingLogs, requestAiTutor, requestVisionGrade } from '@/api/ai'
import { getProblem, getProblemConcepts, getProblemRecommend } from '@/api/problem'
import { submitProblem } from '@/api/study'
import MathContent from '@/components/common/MathContent.vue'
import ConceptTreePanel from '@/components/study/ConceptTreePanel.vue'
import MarkdownMath from '@/components/study/MarkdownMath.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()
const auth = useAuthStore()

const problemId = computed(() => Number(route.params.problemId))

// 문제 & 선수 개념 & 추천 상태
const problem = ref(null)
const concepts = ref([])
const recommend = ref({ twinProblems: [], steppingStoneProblems: [] })
const loading = ref(true)
const errorMessage = ref('')

// 풀이 타이머 & 채점 상태
const elapsedSeconds = ref(0)
let timerId = null
const submittedAnswer = ref('')
const addToWrongNote = ref(true)
const submitting = ref(false)
const submitResult = ref(null)
const submitError = ref('')

// 하단 3탭 상태 ('concepts' | 'tutor' | 'vision')
const activeTab = ref('concepts')

// AI RAG 튜터 상태
const tutorQuestion = ref('')
const tutorLoading = ref(false)
const tutorResult = ref(null)
const tutorError = ref('')

// 손글씨 Vision 채점 상태
const visionFile = ref(null)
const visionPreviewUrl = ref('')
const visionRotation = ref(0)
const visionAnswer = ref('')
const visionLoading = ref(false)
const visionResult = ref(null)
const visionError = ref('')

// 이 문제의 과거 AI 이력
const coachingHistory = ref([])

const parsedChoices = computed(() => {
  const raw = problem.value?.choices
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

const formattedTimer = computed(() => {
  const min = String(Math.floor(elapsedSeconds.value / 60)).padStart(2, '0')
  const sec = String(elapsedSeconds.value % 60).padStart(2, '0')
  return `${min}:${sec}`
})

function startTimer() {
  stopTimer()
  elapsedSeconds.value = 0
  timerId = window.setInterval(() => {
    elapsedSeconds.value += 1
  }, 1000)
}

function stopTimer() {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
}

function resetLocalState() {
  submittedAnswer.value = ''
  submitResult.value = null
  submitError.value = ''
  tutorQuestion.value = ''
  tutorResult.value = null
  tutorError.value = ''
  clearVisionFile()
  visionAnswer.value = ''
  visionResult.value = null
  visionError.value = ''
  coachingHistory.value = []
}

async function loadProblemData() {
  loading.value = true
  errorMessage.value = ''
  resetLocalState()
  try {
    const [probRes, conceptRes, recRes] = await Promise.all([
      getProblem(problemId.value, false),
      getProblemConcepts(problemId.value),
      getProblemRecommend(problemId.value),
    ])
    problem.value = probRes.data
    concepts.value = conceptRes.data ?? []
    recommend.value = recRes.data ?? { twinProblems: [], steppingStoneProblems: [] }
    startTimer()

    if (auth.isLoggedIn) {
      loadHistory()
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '문제를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  try {
    const { data } = await getCoachingLogs({ problemId: problemId.value, page: 0, size: 10 })
    coachingHistory.value = data.content ?? []
  } catch {
    // 이력 조회 실패는 화면 흐름을 막지 않음
  }
}

async function handleSubmit() {
  submitError.value = ''
  const answer = submittedAnswer.value.trim()
  if (!answer) {
    submitError.value = '답안을 선택하거나 입력해 주세요.'
    return
  }

  submitting.value = true
  try {
    const { data } = await submitProblem({
      problemId: problemId.value,
      submittedAnswer: answer,
      solvedSeconds: elapsedSeconds.value,
      addToWrongNote: addToWrongNote.value,
    })
    submitResult.value = data
    stopTimer()
    const conceptRes = await getProblemConcepts(problemId.value)
    concepts.value = conceptRes.data ?? []
  } catch (error) {
    submitError.value = getErrorMessage(error, '채점 요청에 실패했어요.')
  } finally {
    submitting.value = false
  }
}

async function handleAskTutor() {
  tutorError.value = ''
  tutorLoading.value = true
  try {
    const { data } = await requestAiTutor({
      problemId: problemId.value,
      detailId: submitResult.value?.detailId ?? null,
      submittedAnswer: submitResult.value?.submittedAnswer || submittedAnswer.value.trim() || null,
      studentQuestion: tutorQuestion.value.trim() || null,
    })
    tutorResult.value = data
    loadHistory()
  } catch (error) {
    tutorError.value = getErrorMessage(error, 'AI 튜터 진단에 실패했어요. 잠시 후 다시 시도해 주세요.')
  } finally {
    tutorLoading.value = false
  }
}

function onSelectVisionFile(event) {
  visionError.value = ''
  const file = event.target.files?.[0]
  if (!file) return
  if (!['image/jpeg', 'image/jpg', 'image/png', 'image/webp'].includes(file.type)) {
    visionError.value = 'JPG, PNG, WEBP 이미지 파일만 업로드할 수 있어요.'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    visionError.value = '이미지 크기는 10MB 이하만 가능해요.'
    return
  }
  clearVisionFile()
  visionFile.value = file
  visionPreviewUrl.value = URL.createObjectURL(file)
}

function rotateVisionImage(delta) {
  visionRotation.value = (visionRotation.value + delta + 360) % 360
}

function clearVisionFile() {
  if (visionPreviewUrl.value) {
    URL.revokeObjectURL(visionPreviewUrl.value)
  }
  visionFile.value = null
  visionPreviewUrl.value = ''
  visionRotation.value = 0
}

async function buildRotatedImageFile(file, degrees) {
  const normalized = ((degrees % 360) + 360) % 360
  if (normalized === 0) return file

  const objectUrl = URL.createObjectURL(file)
  try {
    const img = await new Promise((resolve, reject) => {
      const el = new Image()
      el.onload = () => resolve(el)
      el.onerror = reject
      el.src = objectUrl
    })

    const swap = normalized === 90 || normalized === 270
    const canvas = document.createElement('canvas')
    canvas.width = swap ? img.naturalHeight : img.naturalWidth
    canvas.height = swap ? img.naturalWidth : img.naturalHeight

    const ctx = canvas.getContext('2d')
    ctx.translate(canvas.width / 2, canvas.height / 2)
    ctx.rotate((normalized * Math.PI) / 180)
    ctx.drawImage(img, -img.naturalWidth / 2, -img.naturalHeight / 2)

    const outputType = ['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
      ? file.type
      : 'image/jpeg'
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, outputType, 0.92))
    if (!blob) return file
    return new File([blob], file.name || 'handwriting.jpg', { type: outputType })
  } finally {
    URL.revokeObjectURL(objectUrl)
  }
}

async function handleVisionGrade() {
  visionError.value = ''
  if (!visionFile.value) {
    visionError.value = '손글씨 풀이 사진을 먼저 선택해 주세요.'
    return
  }
  visionLoading.value = true
  try {
    const uploadImage = await buildRotatedImageFile(visionFile.value, visionRotation.value)
    const { data } = await requestVisionGrade({
      problemId: problemId.value,
      image: uploadImage,
      detailId: submitResult.value?.detailId ?? null,
      submittedAnswer: visionAnswer.value.trim() || submittedAnswer.value.trim() || undefined,
    })
    visionResult.value = data
    loadHistory()
  } catch (error) {
    visionError.value = getErrorMessage(error, '손글씨 Vision 채점에 실패했어요.')
  } finally {
    visionLoading.value = false
  }
}

watch(problemId, loadProblemData)
onMounted(loadProblemData)
onBeforeUnmount(() => {
  stopTimer()
  clearVisionFile()
})
</script>

<template>
  <section class="solve-page">
    <div class="top-nav">
      <RouterLink :to="{ name: 'problems' }" class="back-link">← 문제은행으로</RouterLink>
      <div v-if="problem" class="timer-pill">풀이 시간 {{ formattedTimer }}</div>
    </div>

    <p v-if="loading" class="state-box">문제를 불러오는 중…</p>
    <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

    <template v-else-if="problem">
      <!-- 1. 문제 본문 카드 -->
      <article class="card problem-card">
        <div class="meta-bar">
          <span class="tag tag-school">
            {{ problem.school }} {{ problem.grade }} {{ problem.semester }}
          </span>
          <span class="tag tag-category">{{ problem.category }}</span>
          <span class="tag tag-diff">난이도 {{ problem.difficulty }}</span>
          <span class="tag tag-concept">
            핵심 개념:
            <MathContent :content="problem.conceptName" inline />
          </span>
          <span class="problem-code">#{{ problem.problemId }} ({{ problem.problemCode }})</span>
        </div>

        <p v-if="problem.achievementStandard" class="standard-text">
          성취기준 · {{ problem.achievementStandard }}
        </p>

        <div class="question-box">
          <MathContent :content="problem.questionText" mode="html" />
        </div>

        <!-- 객관식 보기 선택 / 주관식 입력 -->
        <div v-if="parsedChoices.length > 0" class="choices-grid">
          <button v-for="choice in parsedChoices" :key="choice.symbol" type="button" class="choice-btn"
            :class="{ selected: submittedAnswer === choice.symbol }" @click="submittedAnswer = choice.symbol">
            <span class="choice-symbol">{{ choice.symbol }}</span>
            <MathContent :content="choice.text" class="choice-text" />
          </button>
        </div>

        <div v-else class="subjective-box">
          <MathContent v-if="problem.choices" :content="problem.choices" class="raw-choices" />
          <input v-model="submittedAnswer" type="text" class="input"
            placeholder="정답을 입력하세요 (객관식 번호 1~5 또는 주관식 수식/숫자)" />
        </div>

        <p v-if="submitError" class="alert alert-error" role="alert">{{ submitError }}</p>

        <div class="submit-bar">
          <label class="checkbox-label">
            <input v-model="addToWrongNote" type="checkbox" />
            오답 시 오답노트에 자동 등록
          </label>

          <div class="submit-actions">
            <RouterLink v-if="!auth.isLoggedIn" :to="{ name: 'login', query: { redirect: route.fullPath } }"
              class="btn btn-primary">
              로그인하고 채점하기
            </RouterLink>
            <button v-else type="button" class="btn btn-primary" :disabled="submitting" @click="handleSubmit">
              {{ submitting ? '채점 중…' : '답안 제출 · 자동 채점' }}
            </button>
          </div>
        </div>
      </article>

      <!-- 2. 채점 결과 & 모범 해설 -->
      <article v-if="submitResult" class="card result-card"
        :class="submitResult.correct ? 'result-correct' : 'result-wrong'">
        <div class="result-head">
          <div>
            <strong class="result-title">
              {{ submitResult.correct ? '정답입니다!' : '오답입니다. 선수 개념과 풀이를 점검해 보세요.' }}
            </strong>
            <p class="result-meta">
              제출 답안: <strong>
                <MathContent :content="submitResult.submittedAnswer" inline />
              </strong> ·
              정답: <strong>
                <MathContent :content="submitResult.correctAnswer" inline />
              </strong>
            </p>
          </div>

          <div class="result-cta">
            <RouterLink v-if="!submitResult.correct && submitResult.wrongNote"
              :to="{ name: 'wrong-note-detail', params: { detailId: submitResult.detailId } }"
              class="btn btn-primary btn-sm">
              오답 클리닉 처방전 열기
            </RouterLink>
            <button type="button" class="btn btn-secondary btn-sm" @click="activeTab = 'vision'">
              손글씨 과정 첨삭받기
            </button>
          </div>
        </div>

        <div v-if="submitResult.solution" class="solution-box">
          <h3 class="sub-title">모범 해설</h3>
          <MathContent :content="submitResult.solution" mode="html" />
        </div>
      </article>

      <!-- 3. 하단 3탭 클리닉 패널 -->
      <section class="card clinic-card">
        <div class="tab-bar" role="tablist">
          <button type="button" class="tab-btn" :class="{ active: activeTab === 'concepts' }"
            @click="activeTab = 'concepts'">
            선수 개념 구멍 지도 & 추천
          </button>
          <button type="button" class="tab-btn" :class="{ active: activeTab === 'tutor' }" @click="activeTab = 'tutor'">
            AI 개념 역추적 튜터
          </button>
          <button type="button" class="tab-btn" :class="{ active: activeTab === 'vision' }"
            @click="activeTab = 'vision'">
            손글씨 Vision 과정 채점
          </button>
        </div>

        <!-- TAB 1: 선수 개념 구멍 지도 + 쌍둥이/징검다리 추천 -->
        <div v-if="activeTab === 'concepts'" class="tab-panel">
          <ConceptTreePanel :nodes="concepts" />

          <div class="recommend-grid">
            <div class="recommend-col">
              <h3 class="sub-title">쌍둥이 문제 (동일 개념 다지기)</h3>
              <p v-if="!recommend.twinProblems?.length" class="empty-sm">추천 쌍둥이 문제가 없습니다.</p>
              <ul v-else class="rec-list">
                <li v-for="p in recommend.twinProblems" :key="p.problemId">
                  <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="rec-link">
                    <span class="rec-badge">{{ p.difficulty }}</span>
                    <span class="rec-title">
                      #{{ p.problemId }}
                      <MathContent :content="p.conceptName" inline />
                    </span>
                    <span class="rec-go">풀기 →</span>
                  </RouterLink>
                </li>
              </ul>
            </div>

            <div class="recommend-col">
              <h3 class="sub-title">징검다리 문제 (선수 개념 쉬운 연습)</h3>
              <p v-if="!recommend.steppingStoneProblems?.length" class="empty-sm">
                추천 징검다리 문제가 없습니다.
              </p>
              <ul v-else class="rec-list">
                <li v-for="p in recommend.steppingStoneProblems" :key="p.problemId">
                  <RouterLink :to="{ name: 'problem-solve', params: { problemId: p.problemId } }" class="rec-link">
                    <span class="rec-badge rec-step">{{ p.difficulty }}</span>
                    <span class="rec-title">
                      #{{ p.problemId }}
                      <MathContent :content="p.conceptName" inline />
                    </span>
                    <span class="rec-go">풀기 →</span>
                  </RouterLink>
                </li>
              </ul>
            </div>
          </div>
        </div>

        <!-- TAB 2: AI RAG 튜터 -->
        <div v-else-if="activeTab === 'tutor'" class="tab-panel">
          <p v-if="!auth.isLoggedIn" class="login-guide">
            <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="text-link">
              로그인
            </RouterLink>
            후 선수 개념 기반 AI 튜터에게 질문할 수 있어요.
          </p>

          <template v-else>
            <div class="ai-form">
              <textarea v-model="tutorQuestion" class="input textarea" rows="3"
                placeholder="막히는 부분을 자유롭게 물어보세요. 비워두고 누르면 오답 원인과 단계별 풀이를 자동으로 진단해 드려요."></textarea>
              <div class="ai-form-foot">
                <span class="hint">지식 그래프 선수 개념 트리를 근거로 환각 없이 해설합니다.</span>
                <button type="button" class="btn btn-primary" :disabled="tutorLoading" @click="handleAskTutor">
                  {{ tutorLoading ? 'AI 튜터 분석 중 (10~20초)…' : 'AI 튜터 진단받기' }}
                </button>
              </div>
            </div>

            <p v-if="tutorError" class="alert alert-error" role="alert">{{ tutorError }}</p>

            <div v-if="tutorResult" class="ai-output">
              <div class="ai-output-head">
                <strong>AI 튜터 진단 결과</strong>
                <span class="model-badge">{{ tutorResult.usedModel }}</span>
              </div>
              <MarkdownMath :content="tutorResult.aiFeedback" />
            </div>
          </template>
        </div>

        <!-- TAB 3: 손글씨 Vision 채점 -->
        <div v-else class="tab-panel">
          <p v-if="!auth.isLoggedIn" class="login-guide">
            <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="text-link">
              로그인
            </RouterLink>
            후 노트에 푼 손글씨 사진을 올려 부분점수와 오류 단계를 첨삭받을 수 있어요.
          </p>

          <template v-else>
            <div class="vision-form">
              <div class="upload-row">
                <input type="file" accept="image/jpeg,image/png,image/webp" class="file-input"
                  @change="onSelectVisionFile" />
                <input v-model="visionAnswer" type="text" class="input vision-ans-input" placeholder="최종 답안 (선택 입력)" />
                <button type="button" class="btn btn-primary" :disabled="visionLoading || !visionFile"
                  @click="handleVisionGrade">
                  {{ visionLoading ? 'Vision 채점 중 (10~25초)…' : '손글씨 채점 요청' }}
                </button>
              </div>

              <div v-if="visionPreviewUrl" class="preview-box">
                <div class="preview-stage">
                  <img :src="visionPreviewUrl" alt="손글씨 풀이 미리보기" class="preview-img"
                    :style="{ transform: `rotate(${visionRotation}deg)` }" />
                </div>
                <div class="preview-controls">
                  <p class="preview-guide">
                    글씨가 똑바로 보이도록 회전해 주세요. (현재 {{ visionRotation }}°)
                  </p>
                  <div class="rotate-btns">
                    <button type="button" class="btn btn-secondary btn-sm" @click="rotateVisionImage(-90)">
                      ↺ 왼쪽 90°
                    </button>
                    <button type="button" class="btn btn-secondary btn-sm" @click="rotateVisionImage(90)">
                      ↻ 오른쪽 90°
                    </button>
                    <button type="button" class="btn btn-secondary btn-sm" @click="clearVisionFile">
                      사진 제거
                    </button>
                  </div>
                </div>
              </div>
            </div>

            <p v-if="visionError" class="alert alert-error" role="alert">{{ visionError }}</p>

            <div v-if="visionResult" class="ai-output vision-output">
              <div class="vision-score-bar">
                <div class="score-circle">
                  <span class="score-num">{{ visionResult.partialScore }}</span>
                  <span class="score-unit">/ 100점</span>
                </div>
                <div class="score-summary">
                  <div class="score-badges">
                    <span class="pill" :class="visionResult.correct ? 'pill-ok' : 'pill-warn'">
                      {{ visionResult.correct ? '최종 정답' : '과정 보완 필요' }}
                    </span>
                    <span class="model-badge">{{ visionResult.usedModel }}</span>
                  </div>
                  <p v-if="visionResult.errorStep" class="error-step">
                    최초 오류 단계: <strong>{{ visionResult.errorStep }}</strong>
                  </p>
                </div>
              </div>

              <div class="ocr-box">
                <h4 class="sub-title">OCR로 읽은 내 풀이 원문</h4>
                <pre class="ocr-pre">{{ visionResult.ocrExtractedText }}</pre>
              </div>

              <div class="feedback-box">
                <h4 class="sub-title">줄 단위 과정 첨삭</h4>
                <MarkdownMath :content="visionResult.aiFeedback" />
              </div>
            </div>
          </template>
        </div>

        <!-- 과거 이력 (로그인 시) -->
        <div v-if="auth.isLoggedIn && coachingHistory.length > 0" class="history-section">
          <h3 class="sub-title">이 문제의 최근 AI 코칭 · 첨삭 이력 ({{ coachingHistory.length }})</h3>
          <ul class="history-list">
            <li v-for="item in coachingHistory" :key="item.coachingId" class="history-item">
              <div class="history-head">
                <span class="pill" :class="item.coachingType === 'VISION_GRADING' ? 'pill-vision' : 'pill-tutor'">
                  {{
                    item.coachingType === 'VISION_GRADING'
                      ? `Vision 채점 (${item.partialScore ?? 0}점)`
                      : 'AI 튜터'
                  }}
                </span>
                <span class="history-date">{{ formatDateTime(item.createdAt) }}</span>
              </div>
              <details>
                <summary class="history-summary">첨삭 내용 펼쳐보기</summary>
                <pre v-if="item.ocrExtractedText" class="ocr-pre ocr-mini">{{ item.ocrExtractedText }}</pre>
                <MarkdownMath :content="item.aiFeedback" />
              </details>
            </li>
          </ul>
        </div>
      </section>
    </template>
  </section>
</template>

<style scoped>
.solve-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.top-nav {
  display: flex;
  justify-content: space-between;
  align-items: center;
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

.timer-pill {
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.card {
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.state-box {
  padding: 48px;
  text-align: center;
  color: var(--color-text-sub);
}

.meta-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.tag-school {
  background: #f1f3f5;
  color: #495057;
}

.tag-category {
  background: #e7f5ff;
  color: #1971c2;
}

.tag-diff {
  background: #fff4e6;
  color: #d9480f;
}

.tag-concept {
  background: #f3f0ff;
  color: #6741d9;
}

.problem-code {
  margin-left: auto;
  font-size: 12px;
  color: var(--color-text-sub);
}

.standard-text {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.question-box {
  padding: 18px;
  border-radius: var(--radius);
  background: var(--color-bg);
  margin-bottom: 18px;
  font-size: 16px;
}

.choices-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 10px;
  margin-bottom: 18px;
}

.choice-btn {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border: 1.5px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.choice-btn:hover {
  border-color: var(--color-primary);
}

.choice-btn.selected {
  border-color: var(--color-primary);
  background: #eef4ff;
}

.choice-symbol {
  font-size: 18px;
  font-weight: 700;
  color: var(--color-primary);
}

.subjective-box {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 18px;
}

.raw-choices {
  padding: 10px 14px;
  border-radius: var(--radius);
  background: var(--color-bg);
  font-size: 14px;
}

.submit-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}

.checkbox-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: var(--color-text-sub);
  cursor: pointer;
}

.result-correct {
  border-color: #8ce99a;
  background: #f4fce3;
}

.result-wrong {
  border-color: #ffa8a8;
  background: #fff5f5;
}

.result-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.result-title {
  font-size: 17px;
}

.result-meta {
  margin: 4px 0 0;
  font-size: 14px;
}

.result-cta {
  display: flex;
  gap: 8px;
}

.solution-box {
  margin-top: 16px;
  padding: 16px;
  border-radius: var(--radius);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.sub-title {
  margin: 0 0 10px;
  font-size: 15px;
}

.tab-bar {
  display: flex;
  gap: 8px;
  border-bottom: 1px solid var(--color-border);
  padding-bottom: 12px;
  margin-bottom: 18px;
  flex-wrap: wrap;
}

.tab-btn {
  padding: 8px 16px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.tab-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.tab-panel {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.recommend-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.rec-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rec-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  color: var(--color-text);
  text-decoration: none;
  font-size: 14px;
}

.rec-link:hover {
  border-color: var(--color-primary);
}

.rec-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: #fff4e6;
  color: #d9480f;
  font-size: 11px;
  font-weight: 700;
}

.rec-step {
  background: #ebfbee;
  color: #2b8a3e;
}

.rec-title {
  flex: 1;
}

.rec-go {
  font-weight: 700;
  color: var(--color-primary);
  font-size: 13px;
}

.empty-sm {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.login-guide {
  margin: 0;
  padding: 24px;
  border-radius: var(--radius);
  background: var(--color-bg);
  text-align: center;
  color: var(--color-text-sub);
}

.ai-form,
.vision-form {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.textarea {
  height: auto;
  padding: 10px 12px;
  resize: vertical;
  line-height: 1.6;
}

.ai-form-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.hint {
  font-size: 13px;
  color: var(--color-text-sub);
}

.upload-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}

.file-input {
  flex: 1;
  min-width: 200px;
}

.vision-ans-input {
  width: 180px;
}

.preview-box {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 12px;
  border-radius: var(--radius);
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.preview-stage {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 240px;
  height: 240px;
  border-radius: var(--radius);
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  overflow: hidden;
  flex-shrink: 0;
}

.preview-img {
  max-width: 200px;
  max-height: 200px;
  object-fit: contain;
  transition: transform 0.2s ease;
}

.preview-controls {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-guide {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.rotate-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-output {
  padding: 18px;
  border-radius: var(--radius);
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.ai-output-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.model-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: #edf2ff;
  color: #364fc7;
  font-size: 11px;
  font-weight: 700;
}

.vision-score-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
}

.score-circle {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 78px;
  height: 78px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  flex-shrink: 0;
}

.score-num {
  font-size: 24px;
  font-weight: 800;
  line-height: 1;
}

.score-unit {
  font-size: 11px;
  opacity: 0.9;
}

.score-badges {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 6px;
}

.error-step {
  margin: 0;
  font-size: 14px;
  color: #c92a2a;
}

.ocr-box,
.feedback-box {
  margin-top: 14px;
  padding: 14px;
  border-radius: var(--radius);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.ocr-pre {
  margin: 0;
  white-space: pre-wrap;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.6;
}

.ocr-mini {
  margin: 8px 0;
  padding: 10px;
  border-radius: 6px;
  background: var(--color-bg);
}

.pill {
  padding: 2px 9px;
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

.pill-vision {
  background: #f3f0ff;
  color: #6741d9;
}

.pill-tutor {
  background: #e7f5ff;
  color: #1971c2;
}

.history-section {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.history-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.history-item {
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-bg);
}

.history-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
}

.history-date {
  font-size: 12px;
  color: var(--color-text-sub);
}

.history-summary {
  cursor: pointer;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-primary);
  margin-bottom: 8px;
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
}

@media (max-width: 768px) {
  .recommend-grid {
    grid-template-columns: 1fr;
  }
}
</style>
