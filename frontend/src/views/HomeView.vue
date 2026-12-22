<script setup>
import { onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getChallenges } from '@/api/challenge'
import { getDashboardSummary } from '@/api/dashboard'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

// 가입 직후(?welcome=1)에만 환영 메시지를 보여 준다. 새로고침하면 다시 뜨지 않게 쿼리는 바로 지운다.
const welcome = ref(false)

const summary = ref(null)
const loadingSummary = ref(false)

const FEATURES = [
  {
    step: '01',
    tone: 'blue',
    title: '3분 빠른 개념 진단',
    desc: '영역별 핵심 5문항으로 현재 실력과 가장 먼저 메워야 할 취약 영역을 3분 만에 짚어냅니다.',
    to: { name: 'diagnostic' },
    cta: '진단 시작하기',
  },
  {
    step: '02',
    tone: 'emerald',
    title: '단계별 개념 트레일',
    desc: '진단 결과와 연동된 영역별 로드맵을 따라 기초 개념부터 고난도 응용까지 차례대로 정복합니다.',
    to: { name: 'trails' },
    cta: '트레일 살펴보기',
  },
  {
    step: '03',
    tone: 'violet',
    title: '선수 개념 역추적 · AI 튜터',
    desc: '1,631개 개념과 3,446개 연결 그래프로 오답의 뿌리 개념까지 역추적해 눈높이에 맞춰 설명합니다.',
    to: { name: 'problems' },
    cta: '문제은행 풀기',
  },
  {
    step: '04',
    tone: 'amber',
    title: '손글씨 Vision 과정 첨삭',
    desc: '공책 풀이 사진을 올리면 줄 단위로 검산해 과정 부분점수와 처음 어긋난 풀이 단계를 찾아줍니다.',
    to: { name: 'wrong-notes' },
    cta: '오답 클리닉 열기',
  },
]

const STATS = [
  { value: '1,918', unit: '문항', label: '중·고·대학 정제 문제은행' },
  { value: '1,631', unit: '개념', label: '교육과정 수학 개념 사전' },
  { value: '3,446', unit: '연결', label: '선수 ↔ 후속 지식 그래프' },
  { value: '3-Step', unit: '루프', label: '진단 · 첨삭 · 쌍둥이 졸업' },
]

// 챌린지 배너: 로그인하면 참여 중인 챌린지 수와 가장 목표에 가까운 챌린지를 보여 준다. 실패하면 기본 문구
const myChallenges = ref(null)

async function fetchMyChallenges() {
  if (!auth.isLoggedIn) {
    myChallenges.value = null
    return
  }
  try {
    const { data } = await getChallenges({
      joined: true,
      status: 'ongoing',
      myStatus: 'IN_PROGRESS',
      size: 3,
    })
    const closest = [...data.content].sort(
      (a, b) => Number(b.myParticipation?.progressRate ?? 0) - Number(a.myParticipation?.progressRate ?? 0),
    )[0]
    myChallenges.value = { count: data.totalElements, closest }
  } catch {
    myChallenges.value = null
  }
}

async function fetchSummary() {
  fetchMyChallenges()
  if (!auth.isLoggedIn) {
    summary.value = null
    return
  }
  loadingSummary.value = true
  try {
    const { data } = await getDashboardSummary()
    summary.value = data
  } catch {
    summary.value = null
  } finally {
    loadingSummary.value = false
  }
}

watch(() => auth.isLoggedIn, fetchSummary)
onMounted(() => {
  if (route.query.welcome && auth.isLoggedIn) {
    welcome.value = true
    router.replace({ name: 'home' })
  }
  fetchSummary()
})
</script>

<template>
  <div class="home-page">
    <p v-if="welcome" class="alert alert-success welcome" role="status">
      {{ auth.member?.nickname ? `${auth.member.nickname}님, ` : '' }}가입을 환영해요! 이제 오답의
      원인을 함께 찾아봐요.
    </p>

    <!-- 1. 비대칭 수학 노트 Hero + 라이브 프리뷰 카드 -->
    <section class="hero">
      <div class="hero-copy">
        <div class="hero-kicker">
          <span class="kicker-dot" aria-hidden="true"></span>
          지식 그래프 역추적 · 손글씨 Vision AI 수학 플랫폼
        </div>

        <h1 class="hero-title">
          틀린 문제의 <span class="title-highlight">뿌리 개념</span>까지 찾아<br />
          진짜 실력으로 끝내는 <span class="title-brand">Re:Solve</span>
        </h1>

        <p class="hero-desc">
          정답만 맞히고 덮는 오답노트가 아닙니다.
          3분 진단으로 빈틈을 찾고, 선수 개념 역추적과 손글씨 과정 첨삭,
          쌍둥이 극복 졸업까지 하나의 학습 루프로 연결합니다.
        </p>

        <div class="hero-actions">
          <RouterLink :to="{ name: 'diagnostic' }" class="btn btn-primary btn-hero">
            3분 개념 진단 시작하기
            <svg class="icon-sm" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2.2">
              <path d="M4 10h12M11 5l5 5-5 5" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </RouterLink>
          <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary btn-hero">
            개념 트레일 보기
          </RouterLink>
        </div>

        <div class="hero-foot-links">
          <span>바로 풀어보고 싶다면</span>
          <RouterLink :to="{ name: 'problems' }" class="inline-go">
            1,918개 문제은행 둘러보기 →
          </RouterLink>
        </div>
      </div>

      <!-- 우측: Re:Solve 핵심 엔진 시각화 카드 -->
      <div class="hero-preview" aria-label="Re:Solve AI 개념 역추적 및 손글씨 채점 예시">
        <div class="preview-card">
          <div class="preview-top">
            <span class="preview-chip chip-ai">AI 개념 역추적 · Vision 첨삭</span>
            <span class="preview-score">과정 점수 <strong>85점</strong></span>
          </div>

          <div class="preview-problem">
            <div class="prob-head">
              <span class="prob-tag">고등 · 문자와 식</span>
              <span class="prob-mode">손글씨 풀이 검증</span>
            </div>
            <p class="prob-eq">
              <span class="prob-prefix">이차부등식</span>
              <code class="eq-formula">(x − 4)² − 6(x − 4) + 10 &lt; 0</code>
            </p>
          </div>

          <!-- 선수 개념 역추적 체인 -->
          <div class="trace-box">
            <span class="trace-label">역추적된 뿌리 개념</span>
            <div class="trace-chain">
              <span class="node node-weak">이차부등식</span>
              <span class="chain-arrow">→</span>
              <span class="node node-mid">치환 · 인수분해</span>
              <span class="chain-arrow">→</span>
              <span class="node node-root">근과 계수</span>
            </div>
          </div>

          <!-- 손글씨 Vision 진단 바 -->
          <div class="vision-box">
            <div class="vision-row">
              <span>손글씨 2단계 검산</span>
              <span class="vision-warn">전개 부호 실수 감지</span>
            </div>
            <div class="vision-track">
              <div class="vision-fill" style="width: 85%"></div>
            </div>
            <p class="vision-tip">
              치환 설계는 완벽합니다. 상수항 정리 단계만 교정한 뒤 쌍둥이 문항 1개로 졸업해 보세요.
            </p>
          </div>
        </div>
      </div>
    </section>

    <!-- 2. 로그인 회원 전용: 오늘의 학습 현황 -->
    <section v-if="auth.isLoggedIn" class="my-status">
      <div class="status-head">
        <div>
          <span class="status-kicker">TODAY'S PROGRESS</span>
          <h2 class="status-title">
            {{ auth.member?.nickname ?? '회원' }}님의 오늘 학습 현황
          </h2>
        </div>
        <RouterLink :to="{ name: 'dashboard' }" class="btn btn-primary btn-sm">
          입체 대시보드 열기 →
        </RouterLink>
      </div>

      <div v-if="loadingSummary" class="status-grid">
        <div v-for="n in 4" :key="n" class="stat-box">
          <div class="skeleton" style="height: 14px; width: 60%; margin-bottom: 8px"></div>
          <div class="skeleton" style="height: 26px; width: 80%; margin-bottom: 6px"></div>
          <div class="skeleton" style="height: 12px; width: 50%"></div>
        </div>
      </div>

      <div v-else-if="summary" class="status-grid">
        <div class="stat-box">
          <span class="stat-label">오늘 풀이 / 목표</span>
          <strong class="stat-val">
            {{ summary.todaySolvedCount }}<span class="stat-denom"> / {{ summary.dailyGoalCount }}</span>
          </strong>
          <div class="mini-progress">
            <div class="mini-progress-fill" :style="{ width: `${Math.min(100, summary.dailyGoalRate || 0)}%` }"></div>
          </div>
          <span class="stat-sub">달성률 {{ summary.dailyGoalRate }}% · 연속 {{ summary.streakDays }}일</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">누적 정답률</span>
          <strong class="stat-val">{{ summary.overallAccuracyRate }}%</strong>
          <span class="stat-sub">총 {{ summary.totalSolvedCount }}문항 풀이 완료</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">오답 클리닉</span>
          <strong class="stat-val val-warn">{{ summary.unresolvedWrongCount }}건 대기</strong>
          <span class="stat-sub">쌍둥이 극복 완료 {{ summary.resolvedWrongCount }}건</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">Vision 과정 평균</span>
          <strong class="stat-val val-ai">
            {{ summary.avgVisionPartialScore != null ? `${summary.avgVisionPartialScore}점` : '미진행' }}
          </strong>
          <span class="stat-sub">손글씨 첨삭 {{ summary.visionGradingCount }}회 기록</span>
        </div>
      </div>
    </section>

    <!-- 3. 핵심 데이터 지표 바 -->
    <section class="metrics-strip" aria-label="플랫폼 핵심 데이터 지표">
      <div v-for="stat in STATS" :key="stat.label" class="metric-item">
        <div class="metric-val-row">
          <strong class="metric-val">{{ stat.value }}</strong>
          <span class="metric-unit">{{ stat.unit }}</span>
        </div>
        <span class="metric-label">{{ stat.label }}</span>
      </div>
    </section>

    <!-- 4. Re:Solve 4단계 성장 루프 -->
    <section class="features-section">
      <div class="section-head">
        <span class="section-kicker">LEARNING LOOP</span>
        <h2 class="section-title">빈틈을 실력으로 바꾸는 4단계 수학 루프</h2>
        <p class="section-sub">진단부터 개념 복습, AI 과정 첨삭, 쌍둥이 극복 인증까지 끊김 없이 이어집니다.</p>
      </div>

      <div class="feature-grid">
        <RouterLink v-for="item in FEATURES" :key="item.step" :to="item.to" class="feature-card"
          :class="`tone-${item.tone}`">
          <div class="feature-top">
            <span class="step-num">STEP {{ item.step }}</span>
            <span class="feature-arrow" aria-hidden="true">↗</span>
          </div>
          <h3 class="feature-title">{{ item.title }}</h3>
          <p class="feature-desc">{{ item.desc }}</p>
          <span class="feature-cta">{{ item.cta }} →</span>
        </RouterLink>
      </div>
    </section>

    <!-- 5. 커뮤니티 & 챌린지 배너 -->
    <section class="community-banner">
      <div class="banner-card banner-board">
        <div class="banner-copy">
          <span class="banner-tag">COMMUNITY</span>
          <h3 class="banner-title">혼자 막힐 땐 수학 질문방 커뮤니티</h3>
          <p class="banner-desc">
            풀던 문제를 바로 태그해 질문하고, 다른 학습자의 풀이 아이디어를 함께 나눠보세요.
          </p>
        </div>
        <RouterLink :to="{ name: 'boards' }" class="btn btn-secondary banner-btn">
          질문방 가기 →
        </RouterLink>
      </div>

      <div class="banner-card banner-challenge">
        <div class="banner-copy">
          <span class="banner-tag tag-emerald">CHALLENGE</span>
          <h3 class="banner-title">꾸준함을 만드는 학습 습관 챌린지</h3>
          <p v-if="myChallenges?.closest" class="banner-desc">
            참여 중인 챌린지 {{ myChallenges.count }}개 · 가장 가까운 목표
            ‘{{ myChallenges.closest.title }}’
            {{ myChallenges.closest.myParticipation.currentCount }}/{{
              myChallenges.closest.targetCount
            }}
          </p>
          <p v-else class="banner-desc">
            서로 다른 문제를 풀 때마다 참여 중인 챌린지의 진행도가 저절로 올라가요.
          </p>
        </div>
        <RouterLink :to="{ name: 'challenges' }" class="btn btn-secondary banner-btn">
          챌린지 보기 →
        </RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.welcome {
  margin: 0;
}

.home-page {
  display: flex;
  flex-direction: column;
  gap: 32px;
}

/* ───── 1. 비대칭 모눈종이 Hero ───── */
.hero {
  display: grid;
  grid-template-columns: 1.12fr 0.96fr;
  align-items: center;
  gap: 34px;
  padding: 44px 40px;
  border: 1px solid var(--color-border);
  border-radius: 24px;
  background-color: #ffffff;
  background-image:
    radial-gradient(circle at 85% 15%, rgba(47, 84, 235, 0.08) 0%, transparent 45%),
    radial-gradient(circle at 15% 90%, rgba(109, 40, 217, 0.06) 0%, transparent 40%),
    radial-gradient(#d8e0ec 1px, transparent 1px);
  background-size: 100% 100%, 100% 100%, 22px 22px;
  box-shadow: var(--shadow-sm);
}

.hero-copy {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 16px;
}

.hero-kicker {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 13px;
  border: 1px solid var(--color-primary-border);
  border-radius: 999px;
  background: rgba(238, 242, 255, 0.88);
  color: var(--color-primary);
  font-size: 12.5px;
  font-weight: 700;
}

.kicker-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--color-primary);
}

.hero-title {
  margin: 0;
  font-size: 37px;
  font-weight: 800;
  line-height: 1.24;
  letter-spacing: -0.035em;
  color: var(--color-text);
}

.title-highlight {
  color: var(--color-primary);
  background: linear-gradient(transparent 66%, rgba(47, 84, 235, 0.14) 66%);
  padding: 0 2px;
}

.title-brand {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.hero-desc {
  margin: 0;
  max-width: 510px;
  font-size: 15.5px;
  line-height: 1.7;
  color: var(--color-text-sub);
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 4px;
}

.btn-hero {
  min-height: 48px;
  padding: 0 22px;
  font-size: 15px;
  border-radius: 12px;
}

.icon-sm {
  width: 17px;
  height: 17px;
}

.hero-foot-links {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 13.5px;
  color: var(--color-text-muted);
}

.inline-go {
  color: var(--color-text-sub);
  font-weight: 700;
  transition: color 0.15s ease;
}

.inline-go:hover {
  color: var(--color-primary);
}

/* 우측 프리뷰 카드 */
.preview-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 22px;
  border: 1px solid rgba(203, 213, 225, 0.85);
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: var(--shadow-md);
}

.preview-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.preview-chip {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}

.chip-ai {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.preview-score {
  font-size: 13px;
  color: var(--color-text-sub);
}

.preview-score strong {
  color: var(--color-ai);
  font-size: 15px;
}

.preview-problem {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 15px;
  border-radius: 12px;
  background: var(--color-bg);
  border: 1px solid var(--color-border);
}

.prob-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.prob-tag {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-primary);
}

.prob-mode {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--color-text-muted);
}

.prob-eq {
  margin: 0;
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text);
}

.prob-prefix {
  color: var(--color-text-sub);
  font-size: 13px;
}

.eq-formula {
  font-family: 'Cambria Math', 'Times New Roman', serif;
  font-style: italic;
  font-size: 15.5px;
  font-weight: 700;
  letter-spacing: 0.01em;
  color: var(--color-text);
}

.trace-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.trace-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.trace-chain {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.node {
  padding: 5px 10px;
  border-radius: 8px;
  font-size: 12px;
  font-weight: 700;
}

.node-weak {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.node-mid {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.node-root {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.chain-arrow {
  color: var(--color-text-muted);
  font-size: 12px;
  font-weight: 700;
}

.vision-box {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
}

.vision-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  font-weight: 700;
}

.vision-warn {
  color: var(--color-warn);
}

.vision-track {
  height: 7px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
}

.vision-fill {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f54eb 0%, #7c3aed 100%);
}

.vision-tip {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.55;
  color: var(--color-text-sub);
}

/* ───── 2. 로그인 회원 오늘 현황 ───── */
.my-status {
  padding: 24px 26px;
  border: 1px solid var(--color-primary-border);
  border-radius: 20px;
  background: linear-gradient(180deg, #ffffff 0%, #f8faff 100%);
  box-shadow: var(--shadow-sm);
}

.status-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.status-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.06em;
  color: var(--color-primary);
  margin-bottom: 4px;
}

.status-title {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
}

.status-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-box {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 14px;
  background: var(--color-surface);
}

.stat-label {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.stat-val {
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  color: var(--color-primary);
}

.stat-denom {
  font-size: 15px;
  font-weight: 600;
  color: var(--color-text-muted);
}

.val-warn {
  color: var(--color-warn);
}

.val-ai {
  color: var(--color-ai);
}

.mini-progress {
  height: 5px;
  border-radius: 999px;
  background: var(--color-surface-subtle);
  overflow: hidden;
  margin: 2px 0;
}

.mini-progress-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--color-primary);
}

.stat-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

/* ───── 3. 데이터 지표 스트립 ───── */
.metrics-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  overflow: hidden;
}

.metric-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 20px 14px;
  text-align: center;
  position: relative;
}

.metric-item:not(:last-child)::after {
  content: '';
  position: absolute;
  right: 0;
  top: 22%;
  bottom: 22%;
  width: 1px;
  background: var(--color-border);
}

.metric-val-row {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.metric-val {
  font-size: 25px;
  font-weight: 800;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
  color: var(--color-text);
}

.metric-unit {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-primary);
}

.metric-label {
  font-size: 13px;
  color: var(--color-text-sub);
}

/* ───── 4. 4단계 성장 루프 ───── */
.features-section {
  padding-top: 6px;
}

.section-head {
  text-align: center;
  margin-bottom: 20px;
}

.section-kicker {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-primary);
  margin-bottom: 6px;
}

.section-title {
  margin: 0 0 8px;
  font-size: 25px;
  font-weight: 800;
}

.section-sub {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.feature-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.feature-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 24px 26px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
  transition:
    transform 0.18s ease,
    box-shadow 0.18s ease,
    border-color 0.18s ease;
}

.feature-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-md);
  border-color: var(--color-primary-border);
}

.feature-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.step-num {
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.tone-blue .step-num {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.tone-emerald .step-num {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.tone-violet .step-num {
  background: var(--color-ai-soft);
  color: var(--color-ai);
}

.tone-amber .step-num {
  background: var(--color-warn-bg);
  color: var(--color-warn);
}

.feature-arrow {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font-size: 14px;
  font-weight: 700;
  transition:
    background-color 0.15s ease,
    color 0.15s ease;
}

.feature-card:hover .feature-arrow {
  background: var(--color-primary);
  color: #ffffff;
}

.feature-title {
  margin: 2px 0 0;
  font-size: 18.5px;
  font-weight: 800;
}

.feature-desc {
  margin: 0;
  flex: 1;
  font-size: 14.5px;
  color: var(--color-text-sub);
  line-height: 1.65;
}

.feature-cta {
  margin-top: 6px;
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
}

/* ───── 5. 커뮤니티 & 챌린지 배너 ───── */
.community-banner {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.banner-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  padding: 24px 26px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: var(--shadow-xs);
}

.banner-board {
  background: linear-gradient(135deg, #ffffff 0%, #f5f8ff 100%);
}

.banner-challenge {
  background: linear-gradient(135deg, #ffffff 0%, #f2fbf7 100%);
}

.banner-copy {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.banner-tag {
  align-self: flex-start;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.06em;
  color: var(--color-primary);
}

.tag-emerald {
  color: var(--color-success);
}

.banner-title {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
}

.banner-desc {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
  line-height: 1.55;
}

.banner-btn {
  min-height: 40px;
  padding: 0 16px;
  font-size: 13.5px;
  white-space: nowrap;
  flex-shrink: 0;
}

.btn-sm {
  min-height: 38px;
  padding: 0 14px;
  font-size: 13.5px;
}

/* ───── 태블릿 / 모바일 반응형 ───── */
@media (max-width: 980px) {
  .hero {
    grid-template-columns: 1fr;
    padding: 32px 26px;
    gap: 24px;
  }

  .hero-title {
    font-size: 31px;
  }

  .status-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .metrics-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .metric-item:nth-child(2)::after {
    display: none;
  }

  .metric-item:nth-child(1),
  .metric-item:nth-child(2) {
    border-bottom: 1px solid var(--color-border);
  }
}

@media (max-width: 720px) {
  .home-page {
    gap: 24px;
  }

  .hero {
    padding: 24px 18px;
    border-radius: 18px;
  }

  .hero-title {
    font-size: 25px;
  }

  .hero-desc {
    font-size: 14.5px;
  }

  .hero-actions {
    width: 100%;
    flex-direction: column;
  }

  .btn-hero {
    width: 100%;
  }

  .preview-card {
    padding: 18px 16px;
  }

  .my-status {
    padding: 20px 16px;
  }

  .feature-grid,
  .community-banner {
    grid-template-columns: 1fr;
  }

  .banner-card {
    flex-direction: column;
    align-items: stretch;
    padding: 20px 18px;
    gap: 14px;
  }

  .banner-btn {
    width: 100%;
  }

  .section-title {
    font-size: 21px;
  }
}
</style>
