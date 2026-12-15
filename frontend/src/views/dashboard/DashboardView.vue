<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { generateWeeklyReport, getCoachingLogs, getWeeklyReports } from '@/api/ai'
import { getChallenges } from '@/api/challenge'
import { getDashboardOverview } from '@/api/dashboard'
import { getStudyLogs } from '@/api/study'
import { getTrails } from '@/api/trail'
import MathContent from '@/components/common/MathContent.vue'
import AchievementBadgesCard from '@/components/dashboard/AchievementBadgesCard.vue'
import BadgePreviewCard from '@/components/dashboard/BadgePreviewCard.vue'
import StudyHeatmapCard from '@/components/dashboard/StudyHeatmapCard.vue'
import MarkdownMath from '@/components/study/MarkdownMath.vue'
import StudyLogPanel from '@/components/study/StudyLogPanel.vue'
import { computeBadgeSystem } from '@/utils/badges'
import { formatDateTime } from '@/utils/date'
import { getErrorMessage } from '@/utils/error'
import { useMembershipStore } from '@/stores/membership'
import { useAuthStore } from '@/stores/auth'
import { loadArcadeStats } from '@/utils/arcadeStorage'


const REPORT_STAGES = [
  '최근 7일 풀이 통계와 영역별 정답률을 집계하고 있어요…',
  '반복 오답 개념의 뿌리 선수 개념을 지식 그래프에서 분석하고 있어요…',
  '다음 주 3-Step 맞춤형 학습 루틴을 작성하고 있어요…',
]

const HEATMAP_WEEKS = 16
const VALID_TABS = new Set(['overview', 'badges', 'report', 'logs'])

const route = useRoute()
const router = useRouter()
const membership = useMembershipStore()
const auth = useAuthStore()
const arcadeStats = ref(null)

function isQuotaExceededError(error) {
  const status = error?.response?.status
  const code = error?.response?.data?.data?.code || error?.response?.data?.code || error?.code
  return status === 402 || code === 'AI_QUOTA_EXCEEDED'
}

function resolveTab(raw) {
  const val = String(raw || 'overview')
  return VALID_TABS.has(val) ? val : 'overview'
}

const activeTab = ref(resolveTab(route.query.tab))

const overview = ref(null)
const reports = ref([])
const selectedReport = ref(null)
const studyLogs = ref([])
const trails = ref([])
const ragTutorCount = ref(0)
const challengeStats = ref({ completedCount: 0, officialCompletedCount: 0 })

const loading = ref(true)
const errorMessage = ref('')
const generating = ref(false)
const reportStageIdx = ref(0)
let reportStageTimer = null
const reportError = ref('')

const badgeSystem = computed(() =>
  computeBadgeSystem({
    overview: overview.value,
    studyLogs: studyLogs.value,
    trails: trails.value,
    reports: reports.value,
    ragTutorCount: ragTutorCount.value,
    isPro: membership.isPro,
    challengeStats: challengeStats.value,
    arcadeStats: arcadeStats.value,
  }),
)

const maxDailyCount = computed(() => {
  const trends = overview.value?.recentTrends ?? []
  return Math.max(1, ...trends.map((t) => t.solvedCount || 0))
})

function toLocalYmd(date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function getHeatmapDateRange() {
  const end = new Date()
  const start = new Date(end)
  start.setDate(end.getDate() - HEATMAP_WEEKS * 7)
  return {
    fromDate: toLocalYmd(start),
    toDate: toLocalYmd(end),
  }
}

function switchTab(tab) {
  const next = resolveTab(tab)
  activeTab.value = next
  router.replace({
    name: 'dashboard',
    query: next === 'overview' ? {} : { tab: next },
  })
}

watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = resolveTab(tab)
  },
)

function stopReportTimer() {
  if (reportStageTimer !== null) {
    window.clearInterval(reportStageTimer)
    reportStageTimer = null
  }
}

async function fetchAll() {
  arcadeStats.value = loadArcadeStats(auth.member?.memberId)
  loading.value = true
  errorMessage.value = ''
  const range = getHeatmapDateRange()

  try {
    const [ovRes, repRes, logsRes, trailsRes, tutorRes, challengeRes] = await Promise.allSettled([
      getDashboardOverview(),
      getWeeklyReports(),
      getStudyLogs(range),
      getTrails(),
      getCoachingLogs({ coachingType: 'RAG_TUTOR', page: 0, size: 1 }),
      // 챌린지 완주 뱃지용 (실패하면 0)
      getChallenges({ joined: true, myStatus: 'COMPLETED', size: 100 }),
    ])

    if (ovRes.status === 'rejected') {
      throw ovRes.reason
    }

    overview.value = ovRes.value.data
    reports.value = repRes.status === 'fulfilled' ? (repRes.value.data ?? []) : []
    selectedReport.value = reports.value[0] ?? null
    studyLogs.value =
      logsRes.status === 'fulfilled'
        ? (Array.isArray(logsRes.value.data)
          ? logsRes.value.data
          : (logsRes.value.data?.content ?? []))
        : []
    trails.value = trailsRes.status === 'fulfilled' ? (trailsRes.value.data ?? []) : []
    if (tutorRes.status === 'fulfilled') {
      const td = tutorRes.value.data
      ragTutorCount.value = Array.isArray(td)
        ? td.length
        : Number(td?.totalElements ?? td?.content?.length ?? 0)
    }
    if (challengeRes.status === 'fulfilled') {
      const completed = challengeRes.value.data
      challengeStats.value = {
        completedCount: Number(completed?.totalElements ?? 0),
        officialCompletedCount: (completed?.content ?? []).filter((c) => c.official).length,
      }
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '대시보드 데이터를 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

async function refreshOverviewQuietly() {
  const range = getHeatmapDateRange()
  try {
    const [ovRes, logsRes] = await Promise.allSettled([
      getDashboardOverview(),
      getStudyLogs(range),
    ])
    if (ovRes.status === 'fulfilled') {
      overview.value = ovRes.value.data
    }
    if (logsRes.status === 'fulfilled') {
      studyLogs.value = Array.isArray(logsRes.value.data)
        ? logsRes.value.data
        : (logsRes.value.data?.content ?? [])
    }
  } catch {
    // 백그라운드 갱신 실패는 무시
  }
}

async function handleGenerateReport() {
  if (membership.loaded && !membership.canUseAi) {
    membership.openUpgradeModal()
    return
  }
  generating.value = true
  reportError.value = ''
  reportStageIdx.value = 0
  stopReportTimer()
  reportStageTimer = window.setInterval(() => {
    if (reportStageIdx.value < REPORT_STAGES.length - 1) {
      reportStageIdx.value += 1
    }
  }, 4000)

  try {
    const { data } = await generateWeeklyReport(7)
    const idx = reports.value.findIndex((r) => r.reportId === data.reportId)
    if (idx >= 0) {
      reports.value[idx] = data
    } else {
      reports.value.unshift(data)
    }
    selectedReport.value = data
    membership.fetchStatus()
  } catch (error) {
    if (isQuotaExceededError(error)) {
      membership.fetchStatus()
      membership.openUpgradeModal(getErrorMessage(error))
      return
    }
    reportError.value = getErrorMessage(
      error,
      '주간 리포트 생성에 실패했어요. 최근 7일간 풀이 기록이 있는지 확인해 주세요.',
    )
  } finally {
    generating.value = false
    stopReportTimer()
  }
}

function shortDate(iso) {
  return iso ? iso.slice(5) : ''
}

onMounted(fetchAll)
onBeforeUnmount(stopReportTimer)
</script>

<template>
  <section class="dash-page">
    <div class="page-head">
      <div>
        <span class="page-kicker">ANALYTICS &amp; GROWTH</span>
        <div class="title-with-pro">
          <h1 class="page-title">입체 학습 대시보드</h1>
          <RouterLink v-if="membership.isPro" :to="{ name: 'pricing' }" class="dash-pro-badge">
            ✦ PRO D-{{ membership.remainingProDays }}
          </RouterLink>
        </div>
        <p class="page-sub">
          학습 잔디·성취 뱃지·영역 밸런스·AI 주간 리포트와 일일 학습 일지를 한곳에서 관리하세요.
        </p>
      </div>
      <div class="head-actions">
        <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary">개념 트레일</RouterLink>
        <RouterLink :to="{ name: 'wrong-notes' }" class="btn btn-primary">오답 클리닉</RouterLink>
      </div>
    </div>

    <!-- 상단 세부 탭 네비게이션 -->
    <nav class="dash-subnav" role="tablist" aria-label="대시보드 세부 탭">
      <button type="button" role="tab" :aria-selected="activeTab === 'overview'" class="subnav-tab"
        :class="{ active: activeTab === 'overview' }" @click="switchTab('overview')">
        학습 요약
      </button>

      <button type="button" role="tab" :aria-selected="activeTab === 'badges'" class="subnav-tab"
        :class="{ active: activeTab === 'badges' }" @click="switchTab('badges')">
        성취 뱃지
        <span v-if="!loading && overview" class="tab-badge">
          {{ badgeSystem.unlockedCount }}
        </span>
      </button>

      <button type="button" role="tab" :aria-selected="activeTab === 'report'" class="subnav-tab"
        :class="{ active: activeTab === 'report' }" @click="switchTab('report')">
        AI 주간 리포트
        <span v-if="reports.length > 0" class="tab-badge tab-badge-ai">
          {{ reports.length }}
        </span>
      </button>

      <button type="button" role="tab" :aria-selected="activeTab === 'logs'" class="subnav-tab"
        :class="{ active: activeTab === 'logs' }" @click="switchTab('logs')">
        내 학습 일지
      </button>
    </nav>

    <!-- 탭 4: 일일 학습 일지 CRUD -->
    <StudyLogPanel v-if="activeTab === 'logs'" @changed="refreshOverviewQuietly" />

    <!-- 공통 로딩 / 에러 상태 (탭 1~3) -->
    <template v-else>
      <div v-if="loading" class="kpi-grid">
        <div v-for="n in 4" :key="n" class="kpi-card">
          <div class="skeleton" style="height: 14px; width: 55%"></div>
          <div class="skeleton" style="height: 28px; width: 75%"></div>
          <div class="skeleton" style="height: 12px; width: 65%"></div>
        </div>
      </div>

      <p v-else-if="errorMessage" class="alert alert-error" role="alert">{{ errorMessage }}</p>

      <!-- 탭 2: 성취 뱃지 전체 도감 -->
      <AchievementBadgesCard v-else-if="activeTab === 'badges' && overview" :badge-system="badgeSystem" />

      <!-- 탭 3: AI 주간 메타인지 학습 리포트 -->
      <article v-else-if="activeTab === 'report' && overview" class="card report-card">
        <div class="report-head">
          <div>
            <span class="ai-kicker">AI METACOGNITION REPORT</span>
            <h2 class="section-title">AI 주간 메타인지 학습 리포트</h2>
            <p class="section-sub">
              최근 7일간의 영역별 성적과 반복 오답·뿌리 개념을 종합해 다음 주 실천 루틴을 처방합니다.
            </p>
          </div>
          <div class="report-head-right">
            <RouterLink v-if="membership.status" :to="{ name: 'pricing' }" class="report-quota-chip">
              {{ membership.quotaChipText }}
            </RouterLink>
            <button type="button" class="btn btn-ai report-gen-btn" :disabled="generating"
              @click="handleGenerateReport">
              {{ generating ? 'AI 리포트 생성 중…' : '이번 주 AI 리포트 생성' }}
            </button>
          </div>
        </div>

        <div v-if="generating" class="ai-loading-card" role="status" aria-live="polite">
          <div class="ai-loading-head">
            <span class="spinner" aria-hidden="true"></span>
            <div>
              <strong>{{ REPORT_STAGES[reportStageIdx] }}</strong>
              <span class="loading-step-meta">
                단계 {{ reportStageIdx + 1 }} / {{ REPORT_STAGES.length }} · 보통 10~20초 소요됩니다
              </span>
            </div>
          </div>
          <div class="loading-skeletons">
            <div class="skeleton" style="height: 16px; width: 38%"></div>
            <div class="skeleton" style="height: 14px; width: 92%"></div>
            <div class="skeleton" style="height: 14px; width: 78%"></div>
          </div>
        </div>

        <p v-if="reportError" class="alert alert-error" role="alert">{{ reportError }}</p>

        <p v-if="!generating && reports.length === 0" class="empty-sm">
          생성된 주간 리포트가 없습니다. 위 버튼을 눌러 첫 AI 주간 리포트를 받아보세요.
        </p>

        <template v-else-if="reports.length > 0">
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

      <!-- 탭 1: 학습 요약 (컴팩트 오버뷰) -->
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
              {{ overview.summary.todaySolvedCount }}<span class="kpi-denom"> / {{ overview.summary.dailyGoalCount
                }}</span>
            </strong>
            <div class="mini-track">
              <div class="mini-fill" :style="{ width: `${Math.min(100, overview.summary.dailyGoalRate || 0)}%` }"></div>
            </div>
            <span class="kpi-sub">
              연속 {{ overview.summary.streakDays }}일째 · 최장 {{ badgeSystem.longestStreak }}일
            </span>
          </article>

          <article class="kpi-card">
            <span class="kpi-label">오답 클리닉 현황</span>
            <strong class="kpi-value val-emerald">{{ overview.summary.resolvedWrongCount }}건 극복</strong>
            <span class="kpi-sub">미극복 오답 {{ overview.summary.unresolvedWrongCount }}건</span>
          </article>

          <article class="kpi-card">
            <span class="kpi-label">손글씨 Vision 평균</span>
            <strong class="kpi-value val-ai">
              {{
                overview.summary.avgVisionPartialScore != null
                  ? `${overview.summary.avgVisionPartialScore}점`
                  : '기록 없음'
              }}
            </strong>
            <span class="kpi-sub">과정 채점 {{ overview.summary.visionGradingCount }}회 완료</span>
          </article>
        </div>

        <!-- 2. 벤토 2단 그리드: 학습 잔디 (좌) + 성취 뱃지 미리보기 (우) -->
        <div class="bento-row">
          <StudyHeatmapCard :study-logs="studyLogs" :recent-trends="overview.recentTrends"
            :streak-days="overview.summary.streakDays" :weeks="HEATMAP_WEEKS" />
          <BadgePreviewCard :badge-system="badgeSystem" @open-all="switchTab('badges')" />
        </div>

        <!-- 3. 영역별 입체 밸런스 & 최근 7일 추이 -->
        <div class="two-col">
          <article class="card">
            <h2 class="section-title">영역별 밸런스 (정답률 vs Vision)</h2>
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

        <!-- 4. 취약 개념 TOP 5 & 뿌리 선수 개념 역추적 -->
        <article class="card">
          <h2 class="section-title">취약 개념 TOP 5 &amp; 뿌리 선수 개념 처방</h2>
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
                class="btn btn-secondary btn-sm weak-btn">
                개념 복습 →
              </RouterLink>
            </li>
          </ul>
        </article>

        <!-- 5. AI 주간 리포트 바로가기 배너 -->
        <article class="card report-cta-banner">
          <div>
            <span class="ai-kicker">AI METACOGNITION REPORT</span>
            <h3 class="banner-title">
              <template v-if="reports.length > 0">
                최신 주간 리포트 ({{ reports[0].weekStartDate }} ~ {{ reports[0].weekEndDate }})
              </template>
              <template v-else>
                이번 주 AI 메타인지 리포트를 받아보세요
              </template>
            </h3>
            <p class="banner-sub">
              <template v-if="reports.length > 0">
                최취약 영역: <strong>{{ reports[0].weakCategory || '-' }}</strong>
                <template v-if="reports[0].rootConceptName">
                  · 뿌리 개념: <strong>{{ reports[0].rootConceptName }}</strong>
                </template>
              </template>
              <template v-else>
                최근 7일간 풀이 패턴과 뿌리 선수 개념을 분석해 다음 주 3-Step 학습 루틴을 처방합니다.
              </template>
            </p>
          </div>
          <button type="button" class="btn btn-ai banner-btn" @click="switchTab('report')">
            {{ reports.length > 0 ? 'AI 리포트 자세히 보기 →' : 'AI 리포트 생성하러 가기 →' }}
          </button>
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

.page-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-primary);
  margin-bottom: 4px;
}

.page-sub {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.head-actions {
  display: flex;
  gap: 8px;
}

/* ───── 세부 탭 언더라인 네비게이션 ───── */
.dash-subnav {
  display: flex;
  align-items: center;
  gap: 6px;
  border-bottom: 1.5px solid var(--color-border);
  overflow-x: auto;
  scrollbar-width: none;
}

.dash-subnav::-webkit-scrollbar {
  display: none;
}

.subnav-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 11px 16px;
  border: none;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 14.5px;
  font-weight: 700;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.15s ease;
}

.subnav-tab:hover {
  color: var(--color-text);
}

.subnav-tab.active {
  color: var(--color-primary);
}

.subnav-tab.active::after {
  content: '';
  position: absolute;
  left: 8px;
  right: 8px;
  bottom: -1.5px;
  height: 2.5px;
  border-radius: 999px;
  background: var(--color-primary);
}

.tab-badge {
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--color-primary-soft, #eef2ff);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.tab-badge-ai {
  background: var(--color-ai-soft, #f3e8ff);
  color: var(--color-ai, #6d28d9);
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
  padding: 18px 20px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
}

.kpi-label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.kpi-value {
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  color: var(--color-primary);
}

.kpi-denom {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-muted);
}

.val-emerald {
  color: var(--color-success);
}

.val-ai {
  color: var(--color-ai);
}

.mini-track {
  height: 5px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.mini-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
}

.kpi-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

/* ───── 2단 벤토: 학습 잔디 + 대표 뱃지 ───── */
.bento-row {
  display: grid;
  grid-template-columns: minmax(0, 1.48fr) minmax(300px, 1fr);
  gap: 16px;
  align-items: stretch;
}

.two-col {
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 16px;
}

.section-title {
  margin: 0 0 12px;
  font-size: 17.5px;
  font-weight: 800;
}

.section-sub {
  margin: 0;
  font-size: 13.5px;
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
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 11.5px;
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
  font-weight: 600;
  color: var(--color-text-sub);
  flex-shrink: 0;
}

.bar-track {
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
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
  background: var(--color-ai);
}

.trend-chart {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
  height: 168px;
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
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text-sub);
  font-variant-numeric: tabular-nums;
}

.trend-bar-wrap {
  flex: 1;
  width: 24px;
  display: flex;
  align-items: flex-end;
  background: var(--color-surface-subtle);
  border-radius: 7px;
  overflow: hidden;
}

.trend-bar {
  width: 100%;
  min-height: 2px;
  background: #c7d2fe;
  display: flex;
  align-items: flex-end;
}

.trend-bar-correct {
  width: 100%;
  background: var(--color-primary);
}

.trend-date {
  font-size: 11px;
  color: var(--color-text-muted);
  white-space: nowrap;
}

.trend-legend {
  display: flex;
  justify-content: flex-end;
  gap: 14px;
  margin-top: 12px;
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
  background: #c7d2fe;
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
  padding: 15px 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: #fafcff;
}

.weak-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.pill-cat {
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 700;
}

.sem-sub {
  font-size: 12px;
  color: var(--color-text-muted);
}

.weak-stat,
.root-line {
  margin: 4px 0 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

/* ───── 요약 하단 AI 리포트 CTA 배너 ───── */
.report-cta-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  border-color: #ddd6fe;
  background: linear-gradient(135deg, #ffffff 0%, #f8f5ff 100%);
}

.banner-title {
  margin: 0 0 4px;
  font-size: 16.5px;
  font-weight: 800;
}

.banner-sub {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.title-with-pro {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.dash-pro-badge {
  display: inline-flex;
  align-items: center;
  padding: 4px 11px;
  border-radius: 999px;
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

/* ───── AI 리포트 탭 ───── */
.report-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.report-head-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.report-quota-chip {
  padding: 3px 10px;
  border-radius: 999px;
  border: 1px solid #ddd6fe;
  background: #f5f3ff;
  color: var(--color-ai, #6d28d9);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

.ai-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai);
  margin-bottom: 4px;
}

.btn-ai {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
  box-shadow: 0 6px 16px -6px rgba(109, 40, 217, 0.45);
}

.btn-ai:hover:not(:disabled) {
  filter: brightness(1.06);
}

.ai-loading-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 20px;
  margin-bottom: 14px;
  border: 1px solid #ddd6fe;
  border-radius: 14px;
  background: linear-gradient(180deg, #f8f5ff 0%, #ffffff 100%);
}

.ai-loading-head {
  display: flex;
  align-items: center;
  gap: 14px;
}

.ai-loading-head strong {
  display: block;
  font-size: 15px;
  color: var(--color-ai);
}

.loading-step-meta {
  display: block;
  margin-top: 2px;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.spinner {
  width: 26px;
  height: 26px;
  border-radius: 999px;
  border: 3px solid #ddd6fe;
  border-top-color: var(--color-ai);
  animation: spin 0.85s linear infinite;
  flex-shrink: 0;
}

.loading-skeletons {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.report-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.report-tab {
  min-height: 36px;
  padding: 6px 13px;
  border: 1px solid var(--color-border);
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}

.report-tab.active {
  border-color: var(--color-ai);
  background: var(--color-ai);
  color: #ffffff;
}

.report-body {
  padding: 20px;
  border-radius: 14px;
  border: 1px solid var(--color-border);
  background: #fafcff;
  overflow-x: auto;
}

.report-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid var(--color-border);
  font-size: 13.5px;
}

.meta-date {
  margin-left: auto;
  color: var(--color-text-muted);
}

.btn-sm {
  min-height: 36px;
  padding: 0 13px;
  font-size: 13px;
}

@media (max-width: 1080px) {
  .bento-row {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 900px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .two-col {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .head-actions {
    width: 100%;
  }

  .head-actions .btn {
    flex: 1;
  }

  .subnav-tab {
    padding: 10px 12px;
    font-size: 13.5px;
  }

  .weak-btn,
  .report-gen-btn,
  .banner-btn {
    width: 100%;
  }

  .trend-bar-wrap {
    width: 18px;
  }

  .meta-date {
    margin-left: 0;
  }
}
</style>
