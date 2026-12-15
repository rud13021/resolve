<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import GeoTransformGame from '@/components/arcade/GeoTransformGame.vue'
import GraphSniperGame from '@/components/arcade/GraphSniperGame.vue'
import MathleGame from '@/components/arcade/MathleGame.vue'
import SprintGame from '@/components/arcade/SprintGame.vue'
import StatsBalanceGame from '@/components/arcade/StatsBalanceGame.vue'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { loadArcadeStats, updateArcadeStats } from '@/utils/arcadeStorage'

const GAMES = [
  {
    key: 'mathle',
    icon: '🔢',
    label: '수식 워들',
    trailLabel: '수와 연산 · 문자와 식',
    trailCategory: '문자와 식',
    desc: '사칙연산 감각과 제약 조건 기반 논리적 소거법 훈련',
  },
  {
    key: 'graph',
    icon: '📈',
    label: '그래프 저격수',
    trailLabel: '함수 · 수열 · 미적분',
    trailCategory: '함수',
    desc: '계수 변화와 평행이동·볼록성의 기하적 직관 연결',
  },
  {
    key: 'geo',
    icon: '📐',
    label: '도형 변환 랩',
    trailLabel: '기하',
    trailCategory: '기하',
    desc: '평행이동 · 대칭이동 · 90° 회전 합성 공간 추론',
  },
  {
    key: 'stats',
    icon: '🎲',
    label: '통계 밸런스',
    trailLabel: '확률과 통계',
    trailCategory: '확률과 통계',
    desc: '점도표 조작으로 평균·중앙값·범위·이상치 관계 체감',
  },
  {
    key: 'sprint',
    icon: '⚡',
    label: '60초 스프린트',
    trailLabel: '전 영역 · 대학수학',
    trailCategory: '대학수학(현대대수)',
    desc: '영역별 핵심 개념과 대학수학 명제 스피드 훈련',
  },
]

const VALID_KEYS = new Set(GAMES.map((g) => g.key))

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toast = useToastStore()

function resolveGame(raw) {
  const key = String(raw || 'mathle')
  return VALID_KEYS.has(key) ? key : 'mathle'
}

const activeGame = ref(resolveGame(route.query.game))
const memberKey = computed(() => auth.member?.memberId ?? 'guest')
const stats = ref(loadArcadeStats(memberKey.value))

const currentMeta = computed(() => GAMES.find((g) => g.key === activeGame.value) || GAMES[0])

function selectGame(key) {
  activeGame.value = resolveGame(key)
  router.replace({ name: 'arcade', query: { game: activeGame.value } })
}

function handleRecord(payload) {
  stats.value = updateArcadeStats(memberKey.value, (prev) => {
    const next = { totalPlayed: prev.totalPlayed + 1 }
    if (payload.game === 'mathle') {
      if (payload.won) {
        const nextStreak = prev.mathleStreak + 1
        next.mathleWins = prev.mathleWins + 1
        next.mathleStreak = nextStreak
        next.mathleBestStreak = Math.max(prev.mathleBestStreak, nextStreak)
        next.mathleBestTries = prev.mathleBestTries
          ? Math.min(prev.mathleBestTries, payload.tries)
          : payload.tries
      } else {
        next.mathleStreak = 0
      }
    } else if (payload.game === 'graph') {
      next.graphClears = prev.graphClears + 1
      next.graphBestStage = Math.max(prev.graphBestStage, payload.stage)
    } else if (payload.game === 'geo') {
      next.geoClears = prev.geoClears + 1
      next.geoBestStage = Math.max(prev.geoBestStage, payload.stage)
    } else if (payload.game === 'stats') {
      next.statsClears = prev.statsClears + 1
      next.statsBestStage = Math.max(prev.statsBestStage, payload.stage)
    } else if (payload.game === 'sprint') {
      next.sprintPlays = prev.sprintPlays + 1
      next.sprintBestScore = Math.max(prev.sprintBestScore, payload.score)
      next.sprintBestCombo = Math.max(prev.sprintBestCombo, payload.maxCombo)
      if (payload.score > prev.sprintBestScore && payload.score > 0) {
        toast.show(`⚡ 60초 스프린트 신기록 ${payload.score}점 달성!`, { type: 'celebrate' })
      }
    }
    return next
  })
}

watch(memberKey, (id) => { stats.value = loadArcadeStats(id) })
watch(() => route.query.game, (g) => { activeGame.value = resolveGame(g) })
</script>

<template>
  <section class="arcade-page">
    <div class="page-head">
      <div>
        <span class="page-kicker">MATH THINKING ARCADE</span>
        <h1 class="page-title">수학 사고력 아케이드</h1>
        <p class="page-sub">
          개념 트레일 영역별 인터랙티브 워밍업 게임으로 수학적 직관을 깨우고, 바로 본 학습으로 이어가세요.
        </p>
      </div>
      <RouterLink :to="{ name: 'trails' }" class="btn btn-secondary">개념 트레일 전체 보기</RouterLink>
    </div>

    <!-- 내 아케이드 기록 KPI -->
    <div class="stats-strip">
      <div class="stat-pill"><span>워들 성공</span><strong>{{ stats.mathleWins }}승</strong></div>
      <div class="stat-pill"><span>그래프 명중</span><strong>{{ stats.graphClears }}회</strong></div>
      <div class="stat-pill"><span>도형 변환</span><strong>{{ stats.geoClears }}회</strong></div>
      <div class="stat-pill"><span>통계 밸런스</span><strong>{{ stats.statsClears }}회</strong></div>
      <div class="stat-pill"><span>스프린트 최고</span><strong>{{ stats.sprintBestScore }}점</strong></div>
    </div>

    <!-- 5종 트레일 연계 게임 탭 -->
    <nav class="game-tabs" role="tablist" aria-label="수학 아케이드 게임 선택">
      <button v-for="g in GAMES" :key="g.key" type="button" role="tab" :aria-selected="activeGame === g.key"
        class="gtab" :class="{ active: activeGame === g.key }" @click="selectGame(g.key)">
        <span class="gtab-top">{{ g.icon }} {{ g.label }}</span>
        <span class="gtab-trail">{{ g.trailLabel }}</span>
      </button>
    </nav>

    <!-- 게임 본체 카드 -->
    <article class="card game-stage">
      <MathleGame v-if="activeGame === 'mathle'" @record="handleRecord" />
      <GraphSniperGame v-else-if="activeGame === 'graph'" @record="handleRecord" />
      <GeoTransformGame v-else-if="activeGame === 'geo'" @record="handleRecord" />
      <StatsBalanceGame v-else-if="activeGame === 'stats'" @record="handleRecord" />
      <SprintGame v-else @record="handleRecord" />
    </article>

    <!-- 대응 개념 트레일 & 문제은행 양방향 연결 배너 -->
    <article class="card bridge-card">
      <div>
        <span class="bridge-kicker">TRAIL CONNECTION</span>
        <h3 class="bridge-title">
          워밍업 완료! <strong>{{ currentMeta.trailLabel }}</strong> 실전 개념으로 이어가 볼까요?
        </h3>
        <p class="bridge-desc">{{ currentMeta.desc }}</p>
      </div>
      <div class="bridge-actions">
        <RouterLink :to="{ name: 'trail-detail', params: { category: currentMeta.trailCategory } }"
          class="btn btn-primary btn-sm">
          {{ currentMeta.trailCategory }} 트레일 가기 →
        </RouterLink>
        <RouterLink :to="{ name: 'problems', query: { category: currentMeta.trailCategory } }"
          class="btn btn-secondary btn-sm">
          관련 문제 풀기
        </RouterLink>
      </div>
    </article>
  </section>
</template>

<style scoped>
.arcade-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}

.page-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
  margin-bottom: 4px;
}

.page-sub {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.stats-strip {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
}

.stat-pill {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 11px 10px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
}

.stat-pill span {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--color-text-sub);
}

.stat-pill strong {
  font-size: 17px;
  font-weight: 900;
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
}

.game-tabs {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.gtab {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding: 11px 13px;
  border-radius: 13px;
  border: 1.5px solid var(--color-border);
  background: var(--color-surface);
  text-align: left;
  font: inherit;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.gtab:hover {
  border-color: var(--color-primary-border);
  background: #fafcff;
}

.gtab.active {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  box-shadow: var(--shadow-xs);
}

.gtab-top {
  font-size: 14px;
  font-weight: 800;
  color: var(--color-text);
}

.gtab.active .gtab-top {
  color: var(--color-primary);
}

.gtab-trail {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--color-text-muted);
}

.game-stage {
  padding: 24px;
}

.bridge-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  border-color: #ddd6fe;
  background: linear-gradient(135deg, #ffffff 0%, #f8f5ff 100%);
}

.bridge-kicker {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
  margin-bottom: 4px;
}

.bridge-title {
  margin: 0 0 4px;
  font-size: 16px;
  font-weight: 800;
}

.bridge-desc {
  margin: 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.bridge-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.btn-sm {
  min-height: 36px;
  padding: 0 14px;
  font-size: 13px;
}

@media (max-width: 900px) {
  .stats-strip {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .game-tabs {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .game-stage {
    padding: 16px 14px;
  }

  .bridge-actions,
  .bridge-actions .btn {
    width: 100%;
  }
}
</style>
