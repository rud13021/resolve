<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getDiagnosticSet } from '@/api/problem'
import { getStudyLogDetail, getStudyLogs, submitDiagnostic } from '@/api/study'
import MathContent from '@/components/common/MathContent.vue'
import { useAuthStore } from '@/stores/auth'
import { notifyChallengeUpdates } from '@/utils/challenge'
import { getErrorMessage } from '@/utils/error'
import { useMembershipStore } from '@/stores/membership'
import { useToastStore } from '@/stores/toast'

const SCHOOLS = [
  { value: '', label: '내 프로필 학교급 자동' },
  { value: '중학교', label: '중학교 과정' },
  { value: '고등학교', label: '고등학교 과정' },
  { value: '대학교', label: '대학교 기초' },
]

const auth = useAuthStore()
const route = useRoute()
const membership = useMembershipStore()
const toast = useToastStore()

const stage = ref('intro')
const selectedSchool = ref('')
const loading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')


const pastDiagnostics = ref([])
const loadingHistory = ref(false)

const diagnosticSet = ref(null)
const currentIndex = ref(0)
const answers = reactive({})
const questionSeconds = reactive({})
const totalSeconds = ref(0)
let timerId = null

const submitResult = ref(null)
const viewingPastTitle = ref('')

const problems = computed(() => diagnosticSet.value?.problems ?? [])
const currentProblem = computed(() => problems.value[currentIndex.value] ?? null)

const answeredCount = computed(() =>
  problems.value.filter((p) => Boolean(answers[p.problemId]?.trim())).length,
)

const allAnswered = computed(
  () => problems.value.length > 0 && answeredCount.value === problems.value.length,
)

const parsedChoices = computed(() => {
  const raw = currentProblem.value?.choices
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
  const min = String(Math.floor(totalSeconds.value / 60)).padStart(2, '0')
  const sec = String(totalSeconds.value % 60).padStart(2, '0')
  return `${min}:${sec}`
})

async function fetchPastDiagnostics() {
  if (!auth.isLoggedIn) {
    pastDiagnostics.value = []
    return
  }
  loadingHistory.value = true
  try {
    const { data } = await getStudyLogs()
    pastDiagnostics.value = (data ?? []).filter((log) => log.title?.includes('진단')).slice(0, 5)
  } catch {
    pastDiagnostics.value = []
  } finally {
    loadingHistory.value = false
  }
}

async function openPastDiagnostic(log) {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getStudyLogDetail(log.logId)
    const items = data?.details ?? data?.items ?? []
    if (!items.length) {
      errorMessage.value = '해당 진단 세션의 문항 상세 기록이 없습니다.'
      return
    }

    const totalCount = items.length
    const correctCount = items.filter((d) => d.correct).length
    const accuracyRate = Math.round((correctCount / totalCount) * 1000) / 10

    const catMap = new Map()
    for (const d of items) {
      const cat = d.category || '기타'
      if (!catMap.has(cat)) catMap.set(cat, { category: cat, totalCount: 0, correctCount: 0 })
      const entry = catMap.get(cat)
      entry.totalCount += 1
      if (d.correct) entry.correctCount += 1
    }
    const categoryResults = [...catMap.values()].map((c) => ({
      ...c,
      accuracyRate: Math.round((c.correctCount / c.totalCount) * 1000) / 10,
    }))
    const weakest = [...categoryResults].sort((a, b) => a.accuracyRate - b.accuracyRate)[0]

    totalSeconds.value = items.reduce((sum, d) => sum + (d.solvedSeconds || 0), 0)
    viewingPastTitle.value = `${log.studyDate} · ${log.title}`
    diagnosticSet.value = { problems: items }
    submitResult.value = {
      logId: log.logId,
      totalCount,
      correctCount,
      accuracyRate,
      weakestCategory: weakest?.category ?? null,
      categoryResults,
      results: items,
    }
    stage.value = 'result'
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '이전 진단 결과를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function startTimer() {
  stopTimer()
  totalSeconds.value = 0
  timerId = window.setInterval(() => {
    totalSeconds.value += 1
    const pid = currentProblem.value?.problemId
    if (pid != null) {
      questionSeconds[pid] = (questionSeconds[pid] || 0) + 1
    }
  }, 1000)
}

function stopTimer() {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
}

function clearMaps() {
  for (const key of Object.keys(answers)) delete answers[key]
  for (const key of Object.keys(questionSeconds)) delete questionSeconds[key]
}

async function startDiagnostic() {
  loading.value = true
  errorMessage.value = ''
  clearMaps()
  submitResult.value = null
  viewingPastTitle.value = ''
  try {
    const { data } = await getDiagnosticSet(selectedSchool.value || undefined)
    if (!data?.problems?.length) {
      errorMessage.value = '진단 문항을 추출하지 못했어요. 다른 학교급을 선택해 주세요.'
      return
    }
    diagnosticSet.value = data
    currentIndex.value = 0
    stage.value = 'solving'
    startTimer()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '3분 진단 문항을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

function setAnswer(problemId, value) {
  answers[problemId] = value
}

function goPrev() {
  if (currentIndex.value > 0) currentIndex.value -= 1
}

function goNext() {
  if (currentIndex.value < problems.value.length - 1) currentIndex.value += 1
}

async function handleSubmit() {
  errorMessage.value = ''
  if (!allAnswered.value) {
    const firstUnanswered = problems.value.findIndex((p) => !answers[p.problemId]?.trim())
    if (firstUnanswered >= 0) currentIndex.value = firstUnanswered
    errorMessage.value = '모든 문항의 답안을 선택하거나 입력해 주세요.'
    return
  }

  submitting.value = true
  try {
    const items = problems.value.map((p) => ({
      problemId: p.problemId,
      submittedAnswer: answers[p.problemId].trim(),
      solvedSeconds: questionSeconds[p.problemId] || 1,
    }))
    const { data } = await submitDiagnostic({ items })
    submitResult.value = data
    viewingPastTitle.value = ''
    stopTimer()
    stage.value = 'result'
    // 5문항 반영 결과를 챌린지별로 합쳐 한 번만 알린다.
    notifyChallengeUpdates(
      (data.results ?? []).flatMap((r) => r.challengeUpdates ?? []),
      { oneUnit: false },
    )
    const allUpdates = (data.results ?? []).flatMap((r) => r.challengeUpdates ?? [])
    if (allUpdates.some((u) => u.newlyCompleted || u.newTier === 'GOLD')) {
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
    fetchPastDiagnostics()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '진단 채점에 실패했어요.')
  } finally {
    submitting.value = false
  }
}

function restart() {
  stopTimer()
  clearMaps()
  diagnosticSet.value = null
  submitResult.value = null
  viewingPastTitle.value = ''
  errorMessage.value = ''
  stage.value = 'intro'
}

function findProblemById(problemId) {
  return problems.value.find((p) => p.problemId === problemId)
}

watch(() => auth.isLoggedIn, fetchPastDiagnostics)
onMounted(fetchPastDiagnostics)
onBeforeUnmount(stopTimer)
</script>

<template>
  <section class="diag-page">
    <!-- 1단계: 시작 화면 + 최근 진단 이력 -->
    <template v-if="stage === 'intro'">
      <article class="intro-hero">
        <span class="eyebrow">
          <span class="eyebrow-dot" aria-hidden="true"></span>
          3분 빠른 개념 진단
        </span>
        <h1 class="intro-title">내 수학 개념의 빈틈을 5문항으로 찾아보세요</h1>
        <p class="intro-desc">
          영역별 핵심 5문항을 풀면 가장 취약한 수학 영역을 진단하고, 바로 이어서 정복할 수 있는
          <strong>맞춤형 개념 트레일</strong>을 추천해 드립니다.
        </p>

        <div class="school-selector" role="group" aria-label="학교급 선택">
          <button v-for="s in SCHOOLS" :key="s.value || 'auto'" type="button" class="school-btn"
            :class="{ active: selectedSchool === s.value }" @click="selectedSchool = s.value">
            {{ s.label }}
          </button>
        </div>

        <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

        <div v-if="!auth.isLoggedIn" class="login-notice">
          <p>진단 결과 저장과 맞춤형 개념 트레일 추천을 위해 먼저 로그인해 주세요.</p>
          <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="btn btn-primary btn-lg">
            로그인하고 3분 진단 시작
          </RouterLink>
        </div>

        <div v-else class="intro-actions">
          <button type="button" class="btn btn-primary btn-lg" :disabled="loading" @click="startDiagnostic">
            {{ loading ? '진단 문항 추출 중…' : '3분 진단 시작하기 (5문항) →' }}
          </button>
        </div>
      </article>

      <article v-if="auth.isLoggedIn && (loadingHistory || pastDiagnostics.length > 0)" class="card">
        <div class="section-head-row">
          <h2 class="section-title">내 최근 3분 진단 기록</h2>
          <span class="section-meta">최근 최대 5건</span>
        </div>

        <div v-if="loadingHistory" class="history-skeletons">
          <div v-for="n in 2" :key="n" class="skeleton" style="height: 64px"></div>
        </div>

        <ul v-else class="history-list">
          <li v-for="log in pastDiagnostics" :key="log.logId" class="history-row">
            <div class="history-info">
              <strong>{{ log.title }}</strong>
              <p class="history-meta">
                {{ log.studyDate }} · {{ log.correctCount }} / {{ log.totalCount }}문항 정답
              </p>
            </div>
            <button type="button" class="btn btn-secondary btn-sm history-btn" :disabled="loading"
              @click="openPastDiagnostic(log)">
              결과 리포트 →
            </button>
          </li>
        </ul>
      </article>
    </template>

    <!-- 2단계: 5문항 풀이 화면 -->
    <template v-else-if="stage === 'solving' && currentProblem">
      <div class="solving-head">
        <div class="head-left">
          <span class="pill-school">
            {{ diagnosticSet.targetSchool }}
            <template v-if="diagnosticSet.targetGrade"> · {{ diagnosticSet.targetGrade }}</template>
          </span>
          <strong class="progress-label">
            {{ currentIndex + 1 }} / {{ problems.length }} 문항
            <span class="progress-sub">(응답 {{ answeredCount }}개)</span>
          </strong>
        </div>
        <div class="timer-pill">
          <span class="timer-dot" aria-hidden="true"></span>
          <span>경과 시간</span>
          <strong>{{ formattedTimer }}</strong>
        </div>
      </div>

      <div class="step-dots" role="tablist" aria-label="문항 이동">
        <button v-for="(p, idx) in problems" :key="p.problemId" type="button" class="step-dot" :class="{
          current: idx === currentIndex,
          answered: Boolean(answers[p.problemId]?.trim()),
        }" @click="currentIndex = idx">
          {{ idx + 1 }}번
        </button>
      </div>

      <article class="card problem-card">
        <div class="meta-bar">
          <span class="tag tag-cat">{{ currentProblem.category }}</span>
          <span class="tag tag-diff">난이도 {{ currentProblem.difficulty }}</span>
          <span class="tag tag-concept">
            <MathContent :content="currentProblem.conceptName" inline />
          </span>
        </div>

        <div class="question-box">
          <MathContent :content="currentProblem.questionText" mode="html" />
        </div>

        <div v-if="parsedChoices.length > 0" class="choices-grid">
          <button v-for="c in parsedChoices" :key="c.symbol" type="button" class="choice-btn"
            :class="{ selected: answers[currentProblem.problemId] === c.symbol }"
            @click="setAnswer(currentProblem.problemId, c.symbol)">
            <span class="choice-symbol">{{ c.symbol }}</span>
            <MathContent :content="c.text" class="choice-text" />
          </button>
        </div>

        <div v-else class="subjective-box">
          <MathContent v-if="currentProblem.choices" :content="currentProblem.choices" class="raw-choices" />
          <input :value="answers[currentProblem.problemId] || ''" type="text" class="input" placeholder="정답을 입력하세요"
            @input="setAnswer(currentProblem.problemId, $event.target.value)" />
        </div>

        <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

        <div class="nav-actions">
          <button type="button" class="btn btn-secondary nav-btn" :disabled="currentIndex === 0" @click="goPrev">
            ← 이전 문항
          </button>

          <button v-if="currentIndex < problems.length - 1" type="button" class="btn btn-primary nav-btn"
            @click="goNext">
            다음 문항 →
          </button>
          <button v-else type="button" class="btn btn-primary nav-btn" :disabled="submitting" @click="handleSubmit">
            {{ submitting ? '채점 및 분석 중…' : '진단 완료 · 결과 보기' }}
          </button>
        </div>
      </article>
    </template>

    <!-- 3단계: 진단 결과 & 추천 트레일 연결 -->
    <template v-else-if="stage === 'result' && submitResult">
      <article class="result-hero">
        <div class="hero-top">
          <div class="hero-score-badge">
            <span class="score-big">{{ submitResult.accuracyRate }}%</span>
            <span class="score-cap">{{ submitResult.correctCount }} / {{ submitResult.totalCount }} 정답</span>
          </div>

          <div class="hero-copy">
            <span class="eyebrow">
              {{ viewingPastTitle ? `이전 진단 기록 · ${viewingPastTitle}` : '3분 개념 진단 리포트' }}
            </span>
            <h1 class="result-title">
              가장 먼저 보완할 영역은
              <strong class="weak-cat">{{ submitResult.weakestCategory || '기초 점검' }}</strong>입니다
            </h1>
            <p class="result-sub">총 소요 시간 {{ formattedTimer }} · 아래 맞춤 트레일로 바로 이어서 학습해 보세요.</p>
          </div>
        </div>

        <div class="hero-cta">
          <RouterLink v-if="submitResult.weakestCategory" :to="{
            name: 'trail-detail',
            params: { category: submitResult.weakestCategory },
            query: selectedSchool ? { school: selectedSchool } : undefined,
          }" class="btn btn-primary">
            {{ submitResult.weakestCategory }} 트레일 시작하기 →
          </RouterLink>
          <RouterLink :to="{ name: 'dashboard' }" class="btn btn-secondary">대시보드 확인</RouterLink>
          <button type="button" class="btn btn-secondary" @click="restart">진단 홈으로</button>
        </div>
      </article>

      <article class="card">
        <h2 class="section-title">영역별 진단 결과</h2>
        <ul class="cat-list">
          <li v-for="cat in submitResult.categoryResults" :key="cat.category" class="cat-row">
            <div class="cat-head">
              <strong>
                {{ cat.category }}
                <span v-if="cat.category === submitResult.weakestCategory" class="weak-pill">우선 보완</span>
              </strong>
              <span class="cat-score">{{ cat.correctCount }} / {{ cat.totalCount }} ({{ cat.accuracyRate }}%)</span>
            </div>
            <div class="bar-track">
              <div class="bar-fill" :class="{ weak: cat.category === submitResult.weakestCategory }"
                :style="{ width: `${cat.accuracyRate}%` }"></div>
            </div>
          </li>
        </ul>
      </article>

      <article class="card">
        <h2 class="section-title">문항별 채점 상세 & 바로 복습</h2>
        <ul class="review-list">
          <li v-for="(item, idx) in submitResult.results" :key="item.detailId" class="review-item"
            :class="item.correct ? 'item-ok' : 'item-wrong'">
            <div class="review-head">
              <div class="review-tags">
                <span class="ox-badge" :class="item.correct ? 'ox-ok' : 'ox-wrong'">
                  {{ item.correct ? '정답' : '오답' }}
                </span>
                <strong class="review-concept">
                  {{ idx + 1 }}번 ·
                  <MathContent :content="item.conceptName" inline />
                </strong>
                <span v-if="findProblemById(item.problemId)" class="cat-sub">
                  ({{ findProblemById(item.problemId).category }})
                </span>
              </div>

              <div class="review-links">
                <RouterLink v-if="item.wrongNote"
                  :to="{ name: 'wrong-note-detail', params: { detailId: item.detailId } }"
                  class="btn btn-primary btn-sm">
                  오답 클리닉
                </RouterLink>
                <RouterLink :to="{ name: 'problem-solve', params: { problemId: item.problemId } }"
                  class="btn btn-secondary btn-sm">
                  AI 튜터 · 문제 보기
                </RouterLink>
              </div>
            </div>

            <p class="answer-line">
              내 답안:
              <strong>
                <MathContent :content="item.submittedAnswer" inline />
              </strong>
              <span class="ans-sep">·</span>
              정답:
              <strong>
                <MathContent :content="item.correctAnswer" inline />
              </strong>
            </p>

            <details v-if="item.solution" class="sol-toggle">
              <summary>해설 펼쳐보기</summary>
              <div class="sol-body">
                <MathContent :content="item.solution" mode="html" />
              </div>
            </details>
          </li>
        </ul>
      </article>
    </template>
  </section>
</template>

<style scoped>
.diag-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.intro-hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 16px;
  padding: 44px 28px;
  border: 1px solid var(--color-border);
  border-radius: 22px;
  background-color: #ffffff;
  background-image:
    radial-gradient(circle at 80% 18%, rgba(47, 84, 235, 0.08) 0%, transparent 45%),
    radial-gradient(#d8e0ec 1px, transparent 1px);
  background-size: 100% 100%, 22px 22px;
  box-shadow: var(--shadow-sm);
}

.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 13px;
  border: 1px solid var(--color-primary-border);
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 800;
}

.eyebrow-dot {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: var(--color-primary);
}

.intro-title {
  margin: 0;
  font-size: 29px;
  font-weight: 800;
  letter-spacing: -0.03em;
}

.intro-desc {
  max-width: 540px;
  margin: 0;
  color: var(--color-text-sub);
  font-size: 15px;
  line-height: 1.7;
}

.school-selector {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin: 4px 0;
}

.school-btn {
  min-height: 42px;
  padding: 8px 16px;
  border: 1.5px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease,
    color 0.15s ease;
}

.school-btn:hover {
  border-color: var(--color-primary-border);
  color: var(--color-text);
}

.school-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
  box-shadow: var(--shadow-xs);
}

.login-notice {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  width: 100%;
  max-width: 460px;
  padding: 18px 20px;
  border-radius: 14px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
  color: var(--color-text-sub);
}

.login-notice p {
  margin: 0;
  font-size: 14px;
}

.btn-lg {
  min-height: 48px;
  padding: 0 26px;
  font-size: 15.5px;
  border-radius: 12px;
}

.section-head-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 14px;
}

.section-title {
  margin: 0 0 14px;
  font-size: 18px;
  font-weight: 800;
}

.section-head-row .section-title {
  margin: 0;
}

.section-meta {
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.history-skeletons {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.history-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.history-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fafcff;
}

.history-meta {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

/* ───── 2단계 풀이 ───── */
.solving-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.pill-school {
  padding: 4px 11px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12.5px;
  font-weight: 700;
}

.progress-label {
  font-size: 15px;
  font-weight: 800;
}

.progress-sub {
  font-weight: 600;
  color: var(--color-text-sub);
  margin-left: 4px;
}

.timer-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 14px;
  border-radius: 999px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  box-shadow: var(--shadow-xs);
  font-size: 13px;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.timer-pill strong {
  color: var(--color-text);
}

.timer-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--color-success);
}

.step-dots {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.step-dot {
  min-height: 40px;
  padding: 6px 10px;
  border: 1.5px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease,
    color 0.15s ease;
}

.step-dot.answered {
  background: var(--color-success-bg);
  border-color: #a7f3d0;
  color: var(--color-success);
}

.step-dot.current {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.meta-bar {
  display: flex;
  gap: 7px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.tag {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.tag-cat {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tag-diff {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.tag-concept {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.question-box {
  padding: 20px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
  margin-bottom: 18px;
  font-size: 16px;
  line-height: 1.75;
  overflow-x: auto;
}

.choices-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 18px;
}

.choice-btn {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 54px;
  padding: 12px 15px;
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
  background: #fafcff;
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

.subjective-box {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 18px;
}

.raw-choices {
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--color-bg);
  overflow-x: auto;
}

.nav-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

/* ───── 3단계 결과 ───── */
.result-hero {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 26px;
  border: 1px solid var(--color-primary-border);
  border-radius: 20px;
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 100%);
  box-shadow: var(--shadow-sm);
}

.hero-top {
  display: flex;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
}

.hero-score-badge {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-width: 106px;
  height: 106px;
  padding: 12px;
  border-radius: 20px;
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  box-shadow: var(--shadow-primary);
  flex-shrink: 0;
}

.score-big {
  font-size: 26px;
  font-weight: 800;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.score-cap {
  font-size: 12px;
  opacity: 0.92;
  margin-top: 4px;
}

.hero-copy {
  flex: 1;
  min-width: 220px;
}

.result-title {
  margin: 10px 0 6px;
  font-size: 24px;
  font-weight: 800;
}

.result-sub {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.weak-cat {
  color: var(--color-danger);
}

.hero-cta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.cat-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cat-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  margin-bottom: 6px;
}

.weak-pill {
  display: inline-block;
  margin-left: 6px;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--color-danger-bg);
  color: var(--color-danger);
  font-size: 11px;
  font-weight: 800;
}

.cat-score {
  font-weight: 700;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.bar-track {
  height: 10px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
}

.bar-fill.weak {
  background: var(--color-danger);
}

.review-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.review-item {
  padding: 16px 18px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
}

.item-ok {
  border-color: #a7f3d0;
  background: #f4fdf8;
}

.item-wrong {
  border-color: #fecaca;
  background: #fff7f7;
}

.review-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.review-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.ox-badge {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 800;
}

.ox-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.ox-wrong {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.cat-sub {
  font-size: 13px;
  color: var(--color-text-sub);
}

.review-links {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.answer-line {
  margin: 0 0 8px;
  font-size: 14px;
  color: var(--color-text-sub);
}

.answer-line strong {
  color: var(--color-text);
  margin-left: 3px;
}

.ans-sep {
  margin: 0 6px;
  color: var(--color-border-strong);
}

.sol-toggle summary {
  cursor: pointer;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--color-primary);
  outline: none;
}

.sol-toggle summary:focus-visible {
  text-decoration: underline;
}

.sol-body {
  margin-top: 10px;
  padding: 14px;
  border-radius: 12px;
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  overflow-x: auto;
}

.btn-sm {
  min-height: 36px;
  padding: 0 13px;
  font-size: 13px;
}

@media (max-width: 640px) {
  .intro-hero {
    padding: 28px 18px;
    border-radius: 18px;
  }

  .intro-title {
    font-size: 22px;
  }

  .school-selector {
    width: 100%;
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .intro-actions,
  .intro-actions .btn,
  .history-btn {
    width: 100%;
  }

  .question-box {
    padding: 16px 14px;
    font-size: 15px;
  }

  .choices-grid {
    grid-template-columns: 1fr;
  }

  .nav-actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }

  .nav-btn {
    width: 100%;
  }

  .result-hero {
    padding: 20px 16px;
  }

  .result-title {
    font-size: 20px;
  }

  .hero-cta {
    flex-direction: column;
  }

  .hero-cta .btn {
    width: 100%;
  }

  .review-links {
    width: 100%;
  }

  .review-links .btn {
    flex: 1;
  }
}
</style>
