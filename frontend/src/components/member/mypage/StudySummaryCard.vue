<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { getDashboardSummary } from '@/api/dashboard'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

/**
 * 오늘 학습 현황 (GET /api/dashboard/summary)
 * 응답: { totalSolvedCount, totalCorrectCount, overallAccuracyRate(0~100), todaySolvedCount, dailyGoalCount,
 *   dailyGoalRate(0~100), streakDays, unresolvedWrongCount, resolvedWrongCount, avgVisionPartialScore, visionGradingCount }
 * 하루 목표는 방금 프로필에서 바꿨을 수도 있어 회원 정보(member.dailyGoalCount)를 기준으로 계산한다.
 */
const auth = useAuthStore()
// 첫 불러오기가 끝나면(성공 · 실패) 알린다. 내 활동 탭이 목록 위치로 스크롤을 다시 맞출 때 쓴다.
const emit = defineEmits(['settled'])

const summary = ref(null)
const loading = ref(true)
const errorMessage = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const { data } = await getDashboardSummary()
    summary.value = data
  } catch (error) {
    errorMessage.value = getErrorMessage(error, '학습 현황을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await load()
  emit('settled')
})

const goal = computed(() => auth.member?.dailyGoalCount || summary.value?.dailyGoalCount || 1)
const today = computed(() => summary.value?.todaySolvedCount ?? 0)
const rate = computed(() => Math.min(100, Math.round((today.value / goal.value) * 100)))
</script>

<template>
  <div class="card">
    <div class="card-head">
      <h2 class="section-title">오늘 학습 현황</h2>
      <RouterLink :to="{ name: 'dashboard' }" class="text-link more">
        대시보드에서 자세히 보기 →
      </RouterLink>
    </div>

    <p v-if="loading && !summary" class="state-text" role="status">학습 현황을 불러오는 중…</p>

    <div v-else-if="errorMessage && !summary" class="state-row" role="alert">
      <p>{{ errorMessage }}</p>
      <button type="button" class="btn btn-secondary" @click="load">다시 시도</button>
    </div>

    <template v-else-if="summary">
      <div class="goal">
        <p class="goal-text">
          <strong>{{ today }}</strong> / {{ goal }}문항
          <span class="goal-rate">{{ rate }}%</span>
          <span v-if="rate >= 100" class="goal-done">오늘 목표 달성!</span>
        </p>
        <div
          class="bar"
          role="progressbar"
          :aria-valuenow="rate"
          aria-valuemin="0"
          aria-valuemax="100"
          :aria-label="`오늘 목표 달성률 ${rate}%`"
        >
          <span class="bar-fill" :style="{ width: `${rate}%` }"></span>
        </div>
        <p v-if="summary.totalSolvedCount === 0" class="empty-hint">
          아직 푼 문제가 없어요.
          <RouterLink :to="{ name: 'problems' }" class="text-link">문제 풀러 가기</RouterLink>
        </p>
      </div>

      <dl class="stats">
        <div>
          <dt>연속 학습</dt>
          <dd>{{ summary.streakDays }}일</dd>
        </div>
        <div>
          <dt>누적 풀이</dt>
          <dd>{{ summary.totalSolvedCount }}문항</dd>
        </div>
        <div>
          <dt>정답률</dt>
          <dd>{{ summary.overallAccuracyRate }}%</dd>
        </div>
        <div>
          <dt>남은 오답</dt>
          <dd>{{ summary.unresolvedWrongCount }}개</dd>
        </div>
      </dl>
    </template>
  </div>
</template>

<style scoped>
.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.section-title {
  margin: 0;
  font-size: 17px;
}

.more {
  flex-shrink: 0;
  font-size: 13px;
}

.state-text {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--color-text-sub);
  font-size: 14px;
}

.state-row p {
  margin: 0;
}

.goal-text {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin: 0 0 8px;
  font-size: 15px;
}

.goal-text strong {
  font-size: 24px;
}

.goal-rate {
  color: var(--color-primary);
  font-weight: 700;
}

.goal-done {
  color: var(--color-success);
  font-size: 13px;
  font-weight: 700;
}

.bar {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--color-surface-subtle);
}

.bar-fill {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--color-primary);
  transition: width 0.3s ease;
}

.empty-hint {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--color-text-sub);
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin: 16px 0 0;
}

.stats div {
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: var(--color-bg);
}

.stats dt {
  font-size: 12px;
  color: var(--color-text-sub);
}

.stats dd {
  margin: 2px 0 0;
  font-weight: 700;
}

@media (max-width: 600px) {
  .stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .card-head {
    flex-direction: column;
    gap: 4px;
  }
}
</style>
