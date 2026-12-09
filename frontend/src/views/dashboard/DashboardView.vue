<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { generateWeeklyReport, getWeeklyReports } from '@/api/ai'
import { getDashboardOverview } from '@/api/dashboard'
import MathContent from '@/components/common/MathContent.vue'
import MarkdownMath from '@/components/study/MarkdownMath.vue'
import StudyLogPanel from '@/components/study/StudyLogPanel.vue'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()
const router = useRouter()

const activeTab = ref(route.query.tab === 'logs' ? 'logs' : 'overview')

const overview = ref(null)
const reports = ref([])
const selectedReport = ref(null)

const loading = ref(true)
const errorMessage = ref('')
const generating = ref(false)
const reportError = ref('')

const maxDailyCount = computed(() => {
  const trends = overview.value?.recentTrends ?? []
  return Math.max(1, ...trends.map((t) => t.solvedCount || 0))
})

function switchTab(tab) {
  activeTab.value = tab
  router.replace({
    name: 'dashboard',
    query: tab === 'logs' ? { tab: 'logs' } : {},
  })
}

watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = tab === 'logs' ? 'logs' : 'overview'
  },
)

async function fetchAll() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [ovRes, repRes] = await Promise.all([getDashboardOverview(), getWeeklyReports()])
    overview.value = ovRes.data
    reports.value = repRes.data ?? []
    selectedReport.value = reports.value[0] ?? null
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '대시보드 데이터를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

async function refreshOverviewQuietly() {
  try {
    const { data } = await getDashboardOverview()
    overview.value = data
  } catch {
    // 백그라운드 갱신 실패는 무시
  }
}

async function handleGenerateReport() {
  generating.value = true
  reportError.value = ''
  try {
    const { data } = await generateWeeklyReport(7)
    const idx = reports.value.findIndex((r) => r.reportId === data.reportId)
    if (idx >= 0) {
      reports.value[idx] = data
    } else {
      reports.value.unshift(data)
    }
    selectedReport.value = data
  } catch (error) {
    reportError.value = getErrorMessage(
      error,
      '주간 리포트 생성에 실패했어요. 최근 7일간 풀이 기록이 있는지 확인해 주세요.',
    )
  } finally {
    generating.value = false
  }
}

function shortDate(iso) {
  return iso ? iso.slice(5) : ''
}

onMounted(fetchAll)
</script>

<template>
  <section class="dash-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">입체 학습 대시보드</h1>
        <p class="page-sub">
          정답률·손글씨 과정 부분점수·뿌리 선수 개념 분석과 일일 학습 일지를 한곳에서 관리하세요.
        </p>
      </div>
      <div class="head-actions">
        <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary">개념 트레일</RouterLink>
        <RouterLink :to="{ name: 'wrong-notes' }" class="btn btn-primary">오답 클리닉</RouterLink>
      </div>
    </div>

    <!-- 상단 메인 탭 -->
    <div class="dash-tabs" role="tablist">
      <button type="button" role="tab" :aria-selected="activeTab === 'overview'" class="dash-tab"
        :class="{ active: activeTab === 'overview' }" @click="switchTab('overview')">
        입체 분석 · AI 리포트
      </button>
      <button type="button" role="tab" :aria-selected="activeTab === 'logs'" class="dash-tab"
        :class="{ active: activeTab === 'logs' }" @click="switchTab('logs')">
        내 학습 일지 관리
      </button>
    </div>

    <!-- 탭 2: 일일 학습 일지 CRUD -->
    <StudyLogPanel v-if="activeTab === 'logs'" @changed="refreshOverviewQuietly" />

    <!-- 탭 1: 입체 분석 & 주간 리포트 -->
    <template v-else>
      <p v-if="loading" class="state-box">학습 데이터를 분석하는 중…</p>
      <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <template v-else-if="overview">
        <!-- 1. 요약 KPI 4카드 -->
        <div class="kpi-grid">
          <article class="kpi-card">
            <span class="kpi-label">누적 풀이 / 정답률</span>
            <strong class="kpi-value">{{ overview.summary.totalSolvedCount }}문항</strong>
            <span class="kpi-sub">정답률 {{ overview.summary.overallAccuracyRate }}%</span>
          </article>

          <article class="kpi-card">
            <span class="kpi-label">오늘 목표 · 연속 학습</span>
            <strong class="kpi-value">
              {{ overview.summary.todaySolvedCount }} / {{ overview.summary.dailyGoalCount }}
            </strong>
            <span class="kpi-sub">
              연속 {{ overview.summary.streakDays }}일째 ({{ overview.summary.dailyGoalRate }}%)
            </span>
          </article>

          <article class="kpi-card">
            <span class="kpi-label">오답 클리닉 현황</span>
            <strong class="kpi-value">{{ overview.summary.resolvedWrongCount }}건 극복</strong>
            <span class="kpi-sub">미극복 오답 {{ overview.summary.unresolvedWrongCount }}건</span>
          </article>

          <article class="kpi-card">
            <span class="kpi-label">손글씨 Vision 평균 점수</span>
            <strong class="kpi-value">
              {{
                overview.summary.avgVisionPartialScore != null
                  ? `${overview.summary.avgVisionPartialScore}점`
                  : '기록 없음'
              }}
            </strong>
            <span class="kpi-sub">과정 채점 {{ overview.summary.visionGradingCount }}회 완료</span>
          </article>
        </div>

        <!-- 2. 영역별 입체 밸런스 & 최근 7일 추이 -->
        <div class="two-col">
          <article class="card">
            <h2 class="section-title">영역별 밸런스 (정답률 vs Vision 과정 점수)</h2>
            <p v-if="!overview.categoryBalances?.length" class="empty-sm">
              아직 풀이 기록이 없습니다. 문제를 풀면 영역별 진단이 표시됩니다.
            </p>
            <ul v-else class="balance-list">
              <li v-for="cat in overview.categoryBalances" :key="cat.category" class="balance-item">
                <div class="balance-top">
                  <strong>{{ cat.category }}</strong>
                  <span class="diag-tag">{{ cat.diagnosisTag }}</span>
                </div>
                <div class="bar-group">
                  <div class="bar-row">
                    <span class="bar-label">정답률 {{ cat.accuracyRate }}%</span>
                    <div class="bar-track">
                      <div class="bar-fill bar-acc" :style="{ width: `${cat.accuracyRate}%` }"></div>
                    </div>
                  </div>
                  <div v-if="cat.avgPartialScore != null" class="bar-row">
                    <span class="bar-label">Vision {{ cat.avgPartialScore }}점</span>
                    <div class="bar-track">
                      <div class="bar-fill bar-vis" :style="{ width: `${cat.avgPartialScore}%` }"></div>
                    </div>
                  </div>
                </div>
              </li>
            </ul>
          </article>

          <article class="card">
            <h2 class="section-title">최근 7일 학습 추이</h2>
            <div class="trend-chart">
              <div v-for="day in overview.recentTrends" :key="day.studyDate" class="trend-col">
                <div class="trend-count">{{ day.solvedCount }}</div>
                <div class="trend-bar-wrap">
                  <div class="trend-bar" :style="{ height: `${Math.round((day.solvedCount / maxDailyCount) * 100)}%` }"
                    :title="`${day.studyDate}: 풀이 ${day.solvedCount} / 정답 ${day.correctCount}`">
                    <div class="trend-bar-correct" :style="{
                      height: day.solvedCount
                        ? `${Math.round((day.correctCount / day.solvedCount) * 100)}%`
                        : '0%',
                    }"></div>
                  </div>
                </div>
                <div class="trend-date">{{ shortDate(day.studyDate) }}</div>
              </div>
            </div>
            <div class="trend-legend">
              <span><i class="dot dot-total"></i> 전체 풀이</span>
              <span><i class="dot dot-correct"></i> 정답</span>
            </div>
          </article>
        </div>

        <!-- 3. 취약 개념 TOP 5 & 뿌리 선수 개념 역추적 -->
        <article class="card">
          <h2 class="section-title">취약 개념 TOP 5 & 뿌리 선수 개념 처방</h2>
          <p v-if="!overview.weakConcepts?.length" class="empty-sm">
            반복 오답이 쌓인 취약 개념이 아직 없습니다.
          </p>
          <ul v-else class="weak-list">
            <li v-for="wc in overview.weakConcepts" :key="wc.conceptId" class="weak-item">
              <div class="weak-main">
                <div class="weak-title-row">
                  <span class="pill-cat">{{ wc.category }}</span>
                  <strong>
                    <MathContent :content="wc.conceptName" inline />
                  </strong>
                  <span class="sem-sub">({{ wc.semester }})</span>
                </div>
                <p class="weak-stat">
                  오답 {{ wc.wrongCount }}회 / 전체 {{ wc.solvedCount }}회 (정답률 {{ wc.accuracyRate }}%)
                </p>
                <p v-if="wc.rootPrereqConceptId" class="root-line">
                  역추적 뿌리 개념:
                  <RouterLink :to="{ name: 'trail-node', params: { conceptId: wc.rootPrereqConceptId } }"
                    class="text-link">
                    <MathContent :content="wc.rootPrereqConceptName" inline />
                    ({{ wc.rootPrereqSemester }}) →
                  </RouterLink>
                </p>
              </div>
              <RouterLink :to="{ name: 'trail-node', params: { conceptId: wc.conceptId } }"
                class="btn btn-secondary btn-sm">
                개념 복습하기
              </RouterLink>
            </li>
          </ul>
        </article>

        <!-- 4. AI 주간 메타인지 학습 리포트 -->
        <article class="card report-card">
          <div class="report-head">
            <div>
              <h2 class="section-title">AI 주간 메타인지 학습 리포트</h2>
              <p class="section-sub">
                최근 7일간의 영역별 성적과 반복 오답·뿌리 개념을 종합해 다음 주 실천 루틴을 처방합니다.
              </p>
            </div>
            <button type="button" class="btn btn-primary" :disabled="generating" @click="handleGenerateReport">
              {{ generating ? 'AI 리포트 생성 중 (10~20초)…' : '이번 주 AI 리포트 생성' }}
            </button>
          </div>

          <p v-if="reportError" class="alert alert-error" role="alert">{{ reportError }}</p>

          <p v-if="reports.length === 0" class="empty-sm">
            생성된 주간 리포트가 없습니다. 위 버튼을 눌러 첫 AI 주간 리포트를 받아보세요.
          </p>

          <template v-else>
            <div class="report-tabs">
              <button v-for="r in reports" :key="r.reportId" type="button" class="report-tab"
                :class="{ active: selectedReport?.reportId === r.reportId }" @click="selectedReport = r">
                {{ r.weekStartDate }} ~ {{ r.weekEndDate }}
              </button>
            </div>

            <div v-if="selectedReport" class="report-body">
              <div class="report-meta">
                <span>최취약 영역: <strong>{{ selectedReport.weakCategory || '-' }}</strong></span>
                <span v-if="selectedReport.rootConceptId">
                  뿌리 선수 개념:
                  <RouterLink :to="{ name: 'trail-node', params: { conceptId: selectedReport.rootConceptId } }"
                    class="text-link">
                    <MathContent :content="selectedReport.rootConceptName" inline />
                  </RouterLink>
                </span>
                <span class="meta-date">생성: {{ formatDateTime(selectedReport.createdAt) }}</span>
              </div>
              <MarkdownMath :content="selectedReport.aiReportContent" />
            </div>
          </template>
        </article>
      </template>
    </template>
  </section>
</template>

<style scoped>
.dash-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 14px;
  flex-wrap: wrap;
}

.page-title {
  margin: 0 0 6px;
  font-size: 26px;
}

.page-sub {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.head-actions {
  display: flex;
  gap: 8px;
}

.dash-tabs {
  display: flex;
  gap: 8px;
  border-bottom: 1px solid var(--color-border);
  padding-bottom: 10px;
}

.dash-tab {
  padding: 8px 16px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.dash-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.state-box {
  padding: 48px;
  text-align: center;
  color: var(--color-text-sub);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.kpi-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.kpi-label {
  font-size: 13px;
  color: var(--color-text-sub);
}

.kpi-value {
  font-size: 24px;
  color: var(--color-primary);
}

.kpi-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

.two-col {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 16px;
}

.card {
  padding: 20px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.section-title {
  margin: 0 0 12px;
  font-size: 17px;
}

.section-sub {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.empty-sm {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.balance-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.balance-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.diag-tag {
  padding: 2px 9px;
  border-radius: 999px;
  background: #fff4e6;
  color: #d9480f;
  font-size: 11px;
  font-weight: 700;
}

.bar-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.bar-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.bar-label {
  width: 96px;
  font-size: 12px;
  color: var(--color-text-sub);
  flex-shrink: 0;
}

.bar-track {
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: var(--color-bg);
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
}

.bar-acc {
  background: var(--color-primary);
}

.bar-vis {
  background: #7950f2;
}

.trend-chart {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 8px;
  height: 160px;
  align-items: end;
  padding-top: 12px;
}

.trend-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  height: 100%;
}

.trend-count {
  font-size: 11px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.trend-bar-wrap {
  flex: 1;
  width: 24px;
  display: flex;
  align-items: flex-end;
  background: var(--color-bg);
  border-radius: 6px;
  overflow: hidden;
}

.trend-bar {
  width: 100%;
  min-height: 2px;
  background: #bac8ff;
  display: flex;
  align-items: flex-end;
}

.trend-bar-correct {
  width: 100%;
  background: var(--color-primary);
}

.trend-date {
  font-size: 11px;
  color: var(--color-text-sub);
}

.trend-legend {
  display: flex;
  justify-content: flex-end;
  gap: 14px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--color-text-sub);
}

.dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  margin-right: 4px;
}

.dot-total {
  background: #bac8ff;
}

.dot-correct {
  background: var(--color-primary);
}

.weak-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.weak-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
}

.weak-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.pill-cat {
  padding: 2px 8px;
  border-radius: 999px;
  background: #e7f5ff;
  color: #1971c2;
  font-size: 11px;
  font-weight: 700;
}

.sem-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

.weak-stat,
.root-line {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.report-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.report-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.report-tab {
  padding: 6px 12px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.report-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.report-body {
  padding: 18px;
  border-radius: var(--radius);
  background: var(--color-bg);
}

.report-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--color-border);
  font-size: 13px;
}

.meta-date {
  margin-left: auto;
  color: var(--color-text-sub);
}

.btn-sm {
  height: 34px;
  padding: 0 12px;
  font-size: 13px;
}

@media (max-width: 900px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .two-col {
    grid-template-columns: 1fr;
  }
}
</style>
