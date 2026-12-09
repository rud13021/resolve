<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getDiagnosticSet } from '@/api/problem'
import { getStudyLogDetail, getStudyLogs, submitDiagnostic } from '@/api/study'
import MathContent from '@/components/common/MathContent.vue'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

const SCHOOLS = [
  { value: '', label: '내 프로필 학교급 자동' },
  { value: '중학교', label: '중학교 과정' },
  { value: '고등학교', label: '고등학교 과정' },
  { value: '대학교', label: '대학교 기초' },
]

const auth = useAuthStore()
const route = useRoute()

// 'intro' | 'solving' | 'result'
const stage = ref('intro')
const selectedSchool = ref('')
const loading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')

// 과거 진단 기록 목록
const pastDiagnostics = ref([])
const loadingHistory = ref(false)

// 진단 문제 세트 & 풀이 상태
const diagnosticSet = ref(null)
const currentIndex = ref(0)
const answers = reactive({})
const questionSeconds = reactive({})
const totalSeconds = ref(0)
let timerId = null

// 진단 결과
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
      <article class="card intro-card">
        <span class="eyebrow">3분 빠른 개념 진단</span>
        <h1 class="intro-title">내 수학 개념의 빈틈을 5문항으로 찾아보세요</h1>
        <p class="intro-desc">
          영역별 핵심 5문항을 풀면 가장 취약한 수학 영역을 진단하고, 바로 이어서 정복할 수 있는
          <strong>맞춤형 개념 트레일</strong>을 추천해 드립니다.
        </p>

        <div class="school-selector">
          <button v-for="s in SCHOOLS" :key="s.value || 'auto'" type="button" class="school-btn"
            :class="{ active: selectedSchool === s.value }" @click="selectedSchool = s.value">
            {{ s.label }}
          </button>
        </div>

        <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

        <div v-if="!auth.isLoggedIn" class="login-notice">
          <p>진단 결과 저장과 맞춤형 개념 트레일 추천을 위해 먼저 로그인해 주세요.</p>
          <RouterLink :to="{ name: 'login', query: { redirect: route.fullPath } }" class="btn btn-primary">
            로그인하고 3분 진단 시작
          </RouterLink>
        </div>

        <div v-else class="intro-actions">
          <button type="button" class="btn btn-primary btn-lg" :disabled="loading" @click="startDiagnostic">
            {{ loading ? '진단 문항 추출 중…' : '3분 진단 시작하기 (5문항)' }}
          </button>
        </div>
      </article>

      <article v-if="auth.isLoggedIn && (loadingHistory || pastDiagnostics.length > 0)" class="card">
        <h2 class="section-title">내 최근 3분 진단 기록</h2>
        <p v-if="loadingHistory" class="empty-sm">진단 기록을 불러오는 중…</p>
        <ul v-else class="history-list">
          <li v-for="log in pastDiagnostics" :key="log.logId" class="history-row">
            <div>
              <strong>{{ log.title }}</strong>
              <p class="history-meta">
                {{ log.studyDate }} · {{ log.correctCount }} / {{ log.totalCount }}문항 정답
              </p>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="loading" @click="openPastDiagnostic(log)">
              결과 리포트 보기 →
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
            {{ currentIndex + 1 }} / {{ problems.length }} 문항 (응답 완료 {{ answeredCount }}개)
          </strong>
        </div>
        <div class="timer-pill">경과 시간 {{ formattedTimer }}</div>
      </div>

      <div class="step-dots">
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
            <MathContent :content="c.text" />
          </button>
        </div>

        <div v-else class="subjective-box">
          <MathContent v-if="currentProblem.choices" :content="currentProblem.choices" class="raw-choices" />
          <input :value="answers[currentProblem.problemId] || ''" type="text" class="input" placeholder="정답을 입력하세요"
            @input="setAnswer(currentProblem.problemId, $event.target.value)" />
        </div>

        <p v-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

        <div class="nav-actions">
          <button type="button" class="btn btn-secondary" :disabled="currentIndex === 0" @click="goPrev">
            ← 이전 문항
          </button>

          <div class="nav-right">
            <button v-if="currentIndex < problems.length - 1" type="button" class="btn btn-primary" @click="goNext">
              다음 문항 →
            </button>
            <button v-else type="button" class="btn btn-primary" :disabled="submitting" @click="handleSubmit">
              {{ submitting ? '채점 및 분석 중…' : '진단 완료 · 결과 보기' }}
            </button>
          </div>
        </div>
      </article>
    </template>

    <!-- 3단계: 진단 결과 & 추천 트레일 연결 -->
    <template v-else-if="stage === 'result' && submitResult">
      <article class="card result-hero">
        <div class="hero-top">
          <div>
            <span class="eyebrow">
              {{ viewingPastTitle ? `이전 진단 기록 · ${viewingPastTitle}` : '3분 개념 진단 리포트' }}
            </span>
            <h1 class="result-title">
              {{ submitResult.totalCount }}문항 중
              <strong>{{ submitResult.correctCount }}문항</strong> 정답
              ({{ submitResult.accuracyRate }}%)
            </h1>
            <p class="result-sub">
              총 소요 시간 {{ formattedTimer }} · 가장 먼저 보완할 영역은
              <strong class="weak-cat">{{ submitResult.weakestCategory || '기초 점검' }}</strong>
              입니다.
            </p>
          </div>

          <div class="hero-cta">
            <RouterLink v-if="submitResult.weakestCategory" :to="{
              name: 'trail-detail',
              params: { category: submitResult.weakestCategory },
              query: selectedSchool ? { school: selectedSchool } : undefined,
            }" class="btn btn-primary">
              {{ submitResult.weakestCategory }} 트레일 시작하기 →
            </RouterLink>
            <RouterLink :to="{ name: 'dashboard' }" class="btn btn-secondary">
              대시보드 확인
            </RouterLink>
            <button type="button" class="btn btn-secondary" @click="restart">진단 홈으로</button>
          </div>
        </div>
      </article>

      <article class="card">
        <h2 class="section-title">영역별 진단 결과</h2>
        <ul class="cat-list">
          <li v-for="cat in submitResult.categoryResults" :key="cat.category" class="cat-row">
            <div class="cat-head">
              <strong>{{ cat.category }}</strong>
              <span>{{ cat.correctCount }} / {{ cat.totalCount }} ({{ cat.accuracyRate }}%)</span>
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
                <strong>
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
              내 답안: <strong>
                <MathContent :content="item.submittedAnswer" inline />
              </strong> ·
              정답: <strong>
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
  gap: 20px;
}

.card {
  padding: 24px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.intro-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 16px;
  padding: 40px 24px;
}

.eyebrow {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  background: #edf2ff;
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 700;
}

.intro-title {
  margin: 0;
  font-size: 28px;
}

.intro-desc {
  max-width: 560px;
  margin: 0;
  color: var(--color-text-sub);
  line-height: 1.7;
}

.school-selector {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin: 6px 0;
}

.school-btn {
  padding: 9px 16px;
  border: 1.5px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.school-btn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.login-notice {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 18px 24px;
  border-radius: var(--radius);
  background: var(--color-bg);
  color: var(--color-text-sub);
}

.login-notice p {
  margin: 0;
  font-size: 14px;
}

.btn-lg {
  height: 46px;
  padding: 0 26px;
  font-size: 16px;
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
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-bg);
}

.history-meta {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.empty-sm {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.solving-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.pill-school {
  padding: 3px 10px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 12px;
  font-weight: 700;
}

.progress-label {
  font-size: 15px;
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

.step-dots {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.step-dot {
  padding: 6px 14px;
  border: 1.5px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.step-dot.answered {
  background: #ebfbee;
  border-color: #8ce99a;
  color: #2b8a3e;
}

.step-dot.current {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.meta-bar {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.tag-cat {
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
  font: inherit;
  text-align: left;
  cursor: pointer;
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
}

.nav-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}

.hero-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.result-title {
  margin: 10px 0 6px;
  font-size: 26px;
}

.result-sub {
  margin: 0;
  color: var(--color-text-sub);
}

.weak-cat {
  color: #c92a2a;
}

.hero-cta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.section-title {
  margin: 0 0 14px;
  font-size: 18px;
}

.cat-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cat-head {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
  margin-bottom: 6px;
}

.bar-track {
  height: 10px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
}

.bar-fill.weak {
  background: #fa5252;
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
  padding: 16px;
  border-radius: var(--radius);
  border: 1px solid var(--color-border);
}

.item-ok {
  border-color: #b2f2bb;
  background: #f8fff9;
}

.item-wrong {
  border-color: #ffc9c9;
  background: #fff9f9;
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
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.ox-ok {
  background: #ebfbee;
  color: #2b8a3e;
}

.ox-wrong {
  background: #fff5f5;
  color: #c92a2a;
}

.cat-sub {
  font-size: 13px;
  color: var(--color-text-sub);
}

.review-links {
  display: flex;
  gap: 8px;
}

.answer-line {
  margin: 0 0 8px;
  font-size: 14px;
}

.sol-toggle summary {
  cursor: pointer;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

.sol-body {
  margin-top: 8px;
  padding: 12px;
  border-radius: var(--radius);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
}

.btn-sm {
  height: 32px;
  padding: 0 12px;
  font-size: 13px;
}
</style>
