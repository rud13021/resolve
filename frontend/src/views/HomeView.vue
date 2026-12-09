<script setup>
import { onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter} from 'vue-router'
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
    step: 'STEP 01',
    title: '3분 빠른 개념 진단',
    desc: '영역별 핵심 5문항으로 현재 수학 실력과 가장 시급한 취약 영역을 3분 만에 진단합니다.',
    to: { name: 'diagnostic' },
    cta: '진단 시작하기 →',
  },
  {
    step: 'STEP 02',
    title: '단계별 개념 트레일',
    desc: '진단 결과와 연동된 영역별 로드맵을 따라 기초부터 심화까지 빈틈없이 정복합니다.',
    to: { name: 'trails' },
    cta: '로드맵 살펴보기 →',
  },
  {
    step: 'STEP 03',
    title: '선수 개념 역추적 · AI 튜터',
    desc: '지식 그래프(1,631개 개념 · 3,446개 연결)로 오답의 뿌리 개념까지 역추적해 해설합니다.',
    to: { name: 'problems' },
    cta: '문제은행 풀기 →',
  },
  {
    step: 'STEP 04',
    title: '손글씨 Vision 과정 첨삭',
    desc: '노트에 직접 푼 손글씨 사진을 올리면 줄 단위로 검산해 부분점수와 오류 단계를 짚어줍니다.',
    to: { name: 'wrong-notes' },
    cta: '오답 클리닉 열기 →',
  },
]

const STATS = [
  { value: '1,956', label: '중·고·대학 통합 문제은행' },
  { value: '1,631', label: '교육과정 수학 개념 사전' },
  { value: '3,446', label: '선수 ↔ 후속 개념 지식 그래프' },
  { value: '3-Step', label: '진단 · 첨삭 · 쌍둥이 극복 루프' },
]

async function fetchSummary() {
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

    <!-- 1. Hero 섹션 -->
    <section class="hero">
      <span class="hero-badge">개념 역추적 · AI 첨삭 수학 성장 플랫폼</span>
      <h1 class="hero-title">
        틀린 문제의 <span class="accent">뿌리 개념</span>까지 찾아<br />
        실력으로 완성하는 <span class="accent">Re:Solve</span>
      </h1>
      <p class="hero-desc">
        단순히 정답만 맞히고 끝나는 오답노트가 아닙니다.
        3분 진단으로 빈틈을 찾고, 지식 그래프 선수 개념 역추적과 손글씨 Vision 과정 첨삭,
        쌍둥이 극복 인증까지 한 번에 연결합니다.
      </p>

      <div class="hero-actions">
        <RouterLink :to="{ name: 'diagnostic' }" class="btn btn-primary btn-lg">
          3분 개념 진단 시작하기
        </RouterLink>
        <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary btn-lg">
          단계별 개념 트레일
        </RouterLink>
        <RouterLink :to="{ name: 'problems' }" class="btn btn-ghost btn-lg">
          문제은행 둘러보기
        </RouterLink>
      </div>
    </section>

    <!-- 2. 로그인 회원 전용: 오늘의 학습 현황 요약 배너 -->
    <section v-if="auth.isLoggedIn" class="my-status">
      <div class="status-head">
        <div>
          <h2 class="status-title">
            {{ auth.member?.nickname ?? '회원' }}님의 오늘 학습 현황
          </h2>
          <p class="status-sub">오늘의 목표를 채우고 미극복 오답을 쌍둥이 문제로 졸업해 보세요.</p>
        </div>
        <RouterLink :to="{ name: 'dashboard' }" class="btn btn-primary btn-sm">
          입체 대시보드 전체 보기 →
        </RouterLink>
      </div>

      <p v-if="loadingSummary" class="status-loading">학습 현황을 불러오는 중…</p>

      <div v-else-if="summary" class="status-grid">
        <div class="stat-box">
          <span class="stat-label">오늘 풀이 / 목표</span>
          <strong class="stat-val">
            {{ summary.todaySolvedCount }} / {{ summary.dailyGoalCount }}문항
          </strong>
          <span class="stat-sub">달성률 {{ summary.dailyGoalRate }}% · 연속 {{ summary.streakDays }}일</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">누적 정답률</span>
          <strong class="stat-val">{{ summary.overallAccuracyRate }}%</strong>
          <span class="stat-sub">총 {{ summary.totalSolvedCount }}문항 풀이</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">오답 클리닉</span>
          <strong class="stat-val">미극복 {{ summary.unresolvedWrongCount }}건</strong>
          <span class="stat-sub">극복 완료 {{ summary.resolvedWrongCount }}건</span>
        </div>

        <div class="stat-box">
          <span class="stat-label">Vision 과정 평균</span>
          <strong class="stat-val">
            {{ summary.avgVisionPartialScore != null ? `${summary.avgVisionPartialScore}점` : '미진행' }}
          </strong>
          <span class="stat-sub">손글씨 첨삭 {{ summary.visionGradingCount }}회</span>
        </div>
      </div>
    </section>

    <!-- 3. 플랫폼 데이터 지표 스트립 -->
    <section class="metrics-strip">
      <div v-for="stat in STATS" :key="stat.label" class="metric-item">
        <strong class="metric-val">{{ stat.value }}</strong>
        <span class="metric-label">{{ stat.label }}</span>
      </div>
    </section>

    <!-- 4. Re:Solve 4단계 성장 루프 -->
    <section class="features-section">
      <div class="section-head">
        <h2 class="section-title">Re:Solve만의 4단계 수학 성장 루프</h2>
        <p class="section-sub">진단 → 개념 트레일 → AI 역추적 · 손글씨 첨삭 → 쌍둥이 극복 인증</p>
      </div>

      <div class="feature-grid">
        <article v-for="item in FEATURES" :key="item.step" class="feature-card">
          <span class="step-badge">{{ item.step }}</span>
          <h3 class="feature-title">{{ item.title }}</h3>
          <p class="feature-desc">{{ item.desc }}</p>
          <RouterLink :to="item.to" class="feature-link">{{ item.cta }}</RouterLink>
        </article>
      </div>
    </section>

    <!-- 5. 커뮤니티 & 챌린지 연결 배너 -->
    <section class="community-banner">
      <div class="banner-card">
        <div>
          <h3 class="banner-title">혼자 막힐 땐 수학 질문방 커뮤니티</h3>
          <p class="banner-desc">문제를 바로 태그해 풀이 아이디어를 나누고 다른 학생의 해법을 참고하세요.</p>
        </div>
        <RouterLink :to="{ name: 'boards' }" class="btn btn-secondary">질문방 가기</RouterLink>
      </div>

      <div class="banner-card">
        <div>
          <h3 class="banner-title">꾸준함을 만드는 학습 습관 챌린지</h3>
          <p class="banner-desc">문제를 풀면 참여 중인 챌린지 달성률이 자동으로 채워집니다.</p>
        </div>
        <RouterLink :to="{ name: 'challenges' }" class="btn btn-secondary">챌린지 보기</RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.welcome{
  margin: 0;
}
.home-page {
  display: flex;
  flex-direction: column;
  gap: 36px;
}

.hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 16px;
  padding: 52px 24px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: linear-gradient(180deg, #f5f8ff 0%, var(--color-surface) 100%);
}

.hero-badge {
  padding: 5px 14px;
  border-radius: 999px;
  background: #edf2ff;
  color: var(--color-primary);
  font-size: 13px;
  font-weight: 700;
}

.hero-title {
  margin: 0;
  font-size: 36px;
  line-height: 1.3;
  letter-spacing: -0.02em;
}

.accent {
  color: var(--color-primary);
}

.hero-desc {
  max-width: 620px;
  margin: 0;
  color: var(--color-text-sub);
  font-size: 16px;
  line-height: 1.7;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;
}

.btn-lg {
  height: 46px;
  padding: 0 22px;
  font-size: 15px;
}

.btn-ghost {
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text);
}

.btn-ghost:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.my-status {
  padding: 22px 24px;
  border: 1.5px solid var(--color-primary);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.status-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.status-title {
  margin: 0 0 4px;
  font-size: 19px;
}

.status-sub {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.status-loading {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.status-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-box {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px;
  border-radius: var(--radius);
  background: var(--color-bg);
}

.stat-label {
  font-size: 12px;
  color: var(--color-text-sub);
}

.stat-val {
  font-size: 20px;
  color: var(--color-primary);
}

.stat-sub {
  font-size: 12px;
  color: var(--color-text-sub);
}

.metrics-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.metric-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 20px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  text-align: center;
}

.metric-val {
  font-size: 24px;
  color: var(--color-primary);
}

.metric-label {
  font-size: 13px;
  color: var(--color-text-sub);
}

.section-head {
  text-align: center;
  margin-bottom: 18px;
}

.section-title {
  margin: 0 0 6px;
  font-size: 24px;
}

.section-sub {
  margin: 0;
  font-size: 14px;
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
  padding: 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.step-badge {
  align-self: flex-start;
  padding: 3px 10px;
  border-radius: 999px;
  background: #edf2ff;
  color: var(--color-primary);
  font-size: 11px;
  font-weight: 800;
}

.feature-title {
  margin: 0;
  font-size: 18px;
}

.feature-desc {
  margin: 0;
  flex: 1;
  font-size: 14px;
  color: var(--color-text-sub);
  line-height: 1.65;
}

.feature-link {
  font-size: 14px;
  font-weight: 700;
  color: var(--color-primary);
  text-decoration: none;
}

.feature-link:hover {
  text-decoration: underline;
}

.community-banner {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.banner-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  padding: 20px 22px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
}

.banner-title {
  margin: 0 0 6px;
  font-size: 16px;
}

.banner-desc {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
  line-height: 1.5;
}

.btn-sm {
  height: 36px;
  padding: 0 14px;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 820px) {
  .hero-title {
    font-size: 26px;
  }

  .status-grid,
  .metrics-strip,
  .feature-grid,
  .community-banner {
    grid-template-columns: 1fr;
  }

  .banner-card {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
