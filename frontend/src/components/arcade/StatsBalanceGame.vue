<script setup>
import { computed, ref } from 'vue'

const emit = defineEmits(['record'])

const VALUES = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]

const PRESET_STAGES = [
  {
    title: 'Stage 1 · 대칭 분포 만들기',
    count: 5,
    targetMean: 5,
    targetMedian: 5,
    targetRange: 4,
    hint: '5개 값의 합은 25, 가운데(3번째) 값은 5, 최댓값-최솟값은 4가 되게 배치하세요.',
  },
  {
    title: 'Stage 2 · 오른쪽 꼬리 (평균 > 중앙값)',
    count: 5,
    targetMean: 6,
    targetMedian: 5,
    targetRange: 6,
    hint: '큰 값 쪽에 점을 몰아두면 중앙값(5)보다 평균(6)이 더 커집니다! (합 = 30)',
  },
  {
    title: 'Stage 3 · 이상치의 영향 (평균 < 중앙값)',
    count: 5,
    targetMean: 4,
    targetMedian: 5,
    targetRange: 6,
    hint: '작은 쪽(1~2)에 극단값을 두면 중앙값은 5를 유지하면서 평균만 4로 내려갑니다. (합 = 20)',
  },
  {
    title: 'Stage 4 · 짝수 자료의 중앙값',
    count: 6,
    targetMean: 5,
    targetMedian: 5.5,
    targetRange: 6,
    hint: '6개 자료의 중앙값은 3번째와 4번째 값의 평균이에요! (예: 5와 6, 전체 합 = 30)',
  },
]

const stageNum = ref(1)
const stage = ref(PRESET_STAGES[0])
const counts = ref(Object.fromEntries(VALUES.map((v) => [v, 0])))
const showHint = ref(false)
const cleared = ref(false)

function buildRandomStage(num) {
  for (let tries = 0; tries < 200; tries++) {
    const arr = Array.from({ length: 5 }, () => Math.floor(Math.random() * 10) + 1).sort((a, b) => a - b)
    const sum = arr.reduce((s, v) => s + v, 0)
    const range = arr[arr.length - 1] - arr[0]
    if (sum % 5 === 0 && range >= 2 && range <= 8) {
      return {
        title: `Stage ${num} · 랜덤 통계 밸런스`,
        count: 5,
        targetMean: sum / 5,
        targetMedian: arr[2],
        targetRange: range,
        hint: `5개 자료의 총합은 ${sum}이고, 정렬했을 때 3번째 값이 ${arr[2]}이어야 합니다.`,
      }
    }
  }
  return PRESET_STAGES[0]
}

function loadStage(num) {
  stageNum.value = num
  stage.value = num <= PRESET_STAGES.length ? PRESET_STAGES[num - 1] : buildRandomStage(num)
  counts.value = Object.fromEntries(VALUES.map((v) => [v, 0]))
  showHint.value = false
  cleared.value = false
}

const dataList = computed(() => {
  const list = []
  for (const v of VALUES) {
    for (let i = 0; i < counts.value[v]; i++) list.push(v)
  }
  return list
})

const totalDots = computed(() => dataList.value.length)

const currentMean = computed(() => {
  if (!totalDots.value) return null
  const sum = dataList.value.reduce((a, b) => a + b, 0)
  return Math.round((sum / totalDots.value) * 100) / 100
})

const currentMedian = computed(() => {
  const n = totalDots.value
  if (!n) return null
  const arr = dataList.value
  return n % 2 === 1 ? arr[(n - 1) / 2] : (arr[n / 2 - 1] + arr[n / 2]) / 2
})

const currentRange = computed(() => {
  if (!totalDots.value) return null
  return dataList.value[dataList.value.length - 1] - dataList.value[0]
})

const meanOk = computed(() => currentMean.value !== null && Math.abs(currentMean.value - stage.value.targetMean) < 1e-6)
const medianOk = computed(() => currentMedian.value !== null && Math.abs(currentMedian.value - stage.value.targetMedian) < 1e-6)
const rangeOk = computed(() => currentRange.value !== null && currentRange.value === stage.value.targetRange)
const countOk = computed(() => totalDots.value === stage.value.count)

function checkClear() {
  if (!cleared.value && countOk.value && meanOk.value && medianOk.value && rangeOk.value) {
    cleared.value = true
    emit('record', { game: 'stats', stage: stageNum.value })
  }
}

function addDot(v) {
  if (cleared.value || totalDots.value >= stage.value.count) return
  counts.value[v] += 1
  checkClear()
}

function removeDot(v) {
  if (cleared.value || counts.value[v] <= 0) return
  counts.value[v] -= 1
}
</script>

<template>
  <div class="stats-wrap">
    <div class="game-top">
      <div>
        <span class="stage-pill">{{ stage.title }}</span>
        <h2 class="game-title">통계 밸런스 (Stats Balance)</h2>
        <p class="game-desc">
          점도표에 데이터 {{ stage.count }}개를 배치해 목표 <strong>평균 · 중앙값 · 범위</strong>를 동시에 맞춰보세요.
        </p>
      </div>
      <div class="cnt-pill" :class="{ 'cnt-done': countOk }">
        배치 개수 <strong>{{ totalDots }} / {{ stage.count }}</strong>
      </div>
    </div>

    <!-- 목표 vs 현재 3대 지표 -->
    <div class="metric-grid">
      <div class="metric-card" :class="{ 'm-ok': countOk && meanOk }">
        <span class="m-label">평균 (목표 {{ stage.targetMean }})</span>
        <strong>{{ currentMean ?? '-' }}</strong>
      </div>
      <div class="metric-card" :class="{ 'm-ok': countOk && medianOk }">
        <span class="m-label">중앙값 (목표 {{ stage.targetMedian }})</span>
        <strong>{{ currentMedian ?? '-' }}</strong>
      </div>
      <div class="metric-card" :class="{ 'm-ok': countOk && rangeOk }">
        <span class="m-label">범위 (목표 {{ stage.targetRange }})</span>
        <strong>{{ currentRange ?? '-' }}</strong>
      </div>
    </div>

    <!-- 인터랙티브 점도표 -->
    <div class="dotplot-card">
      <div class="dotplot-cols">
        <div v-for="v in VALUES" :key="v" class="dp-col">
          <div class="dp-stack" @click="addDot(v)">
            <button v-for="n in counts[v]" :key="n" type="button" class="dp-dot" :title="`${v} 제거`"
              @click.stop="removeDot(v)" />
          </div>
          <span class="dp-num">{{ v }}</span>
          <div class="dp-btns">
            <button type="button" class="dp-btn" :disabled="cleared || counts[v] === 0" @click="removeDot(v)">-</button>
            <button type="button" class="dp-btn dp-plus" :disabled="cleared || totalDots >= stage.count"
              @click="addDot(v)">+</button>
          </div>
        </div>
      </div>
      <p class="dp-guide">각 숫자의 <strong>+</strong> 버튼(또는 칸)을 눌러 점을 추가하고, 점을 클릭하면 제거됩니다.</p>
    </div>

    <p v-if="showHint" class="hint-box">💡 {{ stage.hint }}</p>

    <div v-if="cleared" class="clear-banner" role="status">
      <strong>🎲 완벽한 데이터 밸런스! [{{ dataList.join(', ') }}] 로 3대 지표를 모두 맞췄어요!</strong>
      <button type="button" class="btn btn-primary btn-sm" @click="loadStage(stageNum + 1)">
        다음 스테이지 (Stage {{ stageNum + 1 }}) →
      </button>
    </div>

    <div class="foot-bar">
      <button type="button" class="btn btn-secondary btn-sm" @click="showHint = !showHint">
        {{ showHint ? '힌트 숨기기' : '💡 힌트 보기' }}
      </button>
      <button type="button" class="btn btn-secondary btn-sm" @click="loadStage(stageNum)">초기화</button>
    </div>
  </div>
</template>

<style scoped>
.stats-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.game-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.stage-pill {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-ai-soft, #f3e8ff);
  color: var(--color-ai, #6d28d9);
  font-size: 11.5px;
  font-weight: 800;
  margin-bottom: 6px;
}

.game-title {
  margin: 0 0 4px;
  font-size: 19px;
  font-weight: 800;
}

.game-desc {
  margin: 0;
  font-size: 13.5px;
  color: var(--color-text-sub);
}

.cnt-pill {
  padding: 8px 14px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
  font-size: 13px;
  color: var(--color-text-sub);
}

.cnt-pill.cnt-done {
  border-color: #6ee7b7;
  background: #ecfdf5;
  color: var(--color-success);
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.metric-card {
  padding: 14px;
  border-radius: 14px;
  border: 1.5px solid var(--color-border);
  background: #ffffff;
  text-align: center;
}

.metric-card.m-ok {
  border-color: #10b981;
  background: #ecfdf5;
}

.m-label {
  display: block;
  font-size: 12.5px;
  font-weight: 700;
  color: var(--color-text-sub);
  margin-bottom: 4px;
}

.metric-card strong {
  font-size: 22px;
  font-weight: 900;
  color: var(--color-text);
}

.metric-card.m-ok strong {
  color: var(--color-success);
}

.dotplot-card {
  padding: 18px 14px 14px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #fafcff;
}

.dotplot-cols {
  display: grid;
  grid-template-columns: repeat(10, minmax(0, 1fr));
  gap: 6px;
  align-items: end;
}

.dp-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.dp-stack {
  width: 100%;
  min-height: 132px;
  padding: 6px 2px;
  border-radius: 10px;
  border: 1px dashed #cbd5e1;
  background: #ffffff;
  display: flex;
  flex-direction: column-reverse;
  align-items: center;
  gap: 5px;
  cursor: pointer;
}

.dp-dot {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border: none;
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(47, 84, 235, 0.35);
}

.dp-num {
  font-size: 13.5px;
  font-weight: 800;
  color: var(--color-text);
}

.dp-btns {
  display: flex;
  gap: 3px;
}

.dp-btn {
  width: 22px;
  height: 22px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: #ffffff;
  font-weight: 800;
  cursor: pointer;
  line-height: 1;
}

.dp-plus {
  background: var(--color-primary-soft);
  color: var(--color-primary);
  border-color: var(--color-primary-border);
}

.dp-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.dp-guide {
  margin: 12px 0 0;
  text-align: center;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.hint-box {
  margin: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 13px;
  font-weight: 600;
}

.clear-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 16px;
  border-radius: 14px;
  border: 1px solid #a7f3d0;
  background: #ecfdf5;
  color: var(--color-success);
  font-size: 14px;
}

.foot-bar {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.btn-sm {
  min-height: 36px;
  padding: 0 14px;
  font-size: 13px;
}

@media (max-width: 640px) {
  .metric-grid {
    grid-template-columns: 1fr;
  }

  .dotplot-cols {
    gap: 3px;
  }

  .dp-dot {
    width: 14px;
    height: 14px;
  }

  .dp-btn {
    width: 18px;
    height: 20px;
    font-size: 11px;
  }
}
</style>
