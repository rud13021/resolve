<script setup>
import { computed, ref } from 'vue'

const emit = defineEmits(['record'])

const VIEW_SIZE = 400
const RANGE = 6

const PRESET_STAGES = [
  {
    title: 'Stage 1 · 평행이동 기초',
    start: [[0, 0], [2, 0], [0, 2]],
    target: [[2, 1], [4, 1], [2, 3]],
    hint: 'x축 방향으로 +2, y축 방향으로 +1 평행이동해 보세요.',
  },
  {
    title: 'Stage 2 · x축 대칭 + 이동',
    start: [[1, 1], [3, 1], [1, 3]],
    target: [[-1, -1], [1, -1], [-1, -3]],
    hint: '먼저 x축 대칭(y 부호 반전)을 한 뒤 왼쪽으로 2칸 이동해 보세요.',
  },
  {
    title: 'Stage 3 · y축 대칭 + 이동',
    start: [[1, 1], [4, 1], [1, 3]],
    target: [[-1, -1], [-4, -1], [-1, -3]],
    hint: 'y축 대칭(x 부호 반전) 후 아래로 2칸 내려보세요.',
  },
  {
    title: 'Stage 4 · 원점 90° 회전',
    start: [[1, 1], [4, 1], [1, 2]],
    target: [[-1, 1], [-1, 4], [-2, 1]],
    hint: '원점 기준 반시계 90° 회전: (x, y) → (-y, x) 1회로 일치합니다!',
  },
  {
    title: 'Stage 5 · 원점 대칭 + 평행이동',
    start: [[1, 1], [3, 1], [2, 4]],
    target: [[0, 0], [-2, 0], [-1, -3]],
    hint: '원점 대칭(-x, -y) 후 오른쪽 1칸, 위쪽 1칸 이동해 보세요.',
  },
]

const stageNum = ref(1)
const stage = ref(PRESET_STAGES[0])
const currentPts = ref(PRESET_STAGES[0].start.map((p) => [...p]))
const history = ref([])
const moves = ref(0)
const showHint = ref(false)
const cleared = ref(false)
const statusMsg = ref('')

function applyOp(pts, op) {
  switch (op) {
    case 'dx+': return pts.map(([x, y]) => [x + 1, y])
    case 'dx-': return pts.map(([x, y]) => [x - 1, y])
    case 'dy+': return pts.map(([x, y]) => [x, y + 1])
    case 'dy-': return pts.map(([x, y]) => [x, y - 1])
    case 'rx': return pts.map(([x, y]) => [x, -y])
    case 'ry': return pts.map(([x, y]) => [-x, y])
    case 'ro': return pts.map(([x, y]) => [-x, -y])
    case 'rot90': return pts.map(([x, y]) => [-y, x])
    default: return pts
  }
}

function inBounds(pts) {
  return pts.every(([x, y]) => Math.abs(x) <= RANGE && Math.abs(y) <= RANGE)
}

function normalizeKey(pts) {
  return [...pts]
    .sort((a, b) => (a[0] !== b[0] ? a[0] - b[0] : a[1] - b[1]))
    .map(([x, y]) => `${x},${y}`)
    .join('|')
}

function buildRandomStage(num) {
  const base = [[1, 1], [3, 1], [1, 3]]
  const ops = ['rx', 'ry', 'ro', 'rot90', 'dx+', 'dx-', 'dy+', 'dy-']
  for (let tries = 0; tries < 60; tries++) {
    let pts = base.map((p) => [...p])
    const steps = []
    for (let k = 0; k < 3; k++) {
      const op = ops[Math.floor(Math.random() * ops.length)]
      const next = applyOp(pts, op)
      if (inBounds(next)) {
        pts = next
        steps.push(op)
      }
    }
    if (normalizeKey(pts) !== normalizeKey(base)) {
      return {
        title: `Stage ${num} · 랜덤 도형 변환`,
        start: base,
        target: pts,
        hint: `대칭·회전으로 방향을 먼저 맞춘 뒤 평행이동하세요 (최소 ${steps.length}회 이내 가능).`,
      }
    }
  }
  return PRESET_STAGES[0]
}

function loadStage(num) {
  stageNum.value = num
  stage.value = num <= PRESET_STAGES.length ? PRESET_STAGES[num - 1] : buildRandomStage(num)
  currentPts.value = stage.value.start.map((p) => [...p])
  history.value = []
  moves.value = 0
  showHint.value = false
  cleared.value = false
  statusMsg.value = ''
}

function runOp(op) {
  if (cleared.value) return
  const next = applyOp(currentPts.value, op)
  if (!inBounds(next)) {
    statusMsg.value = '좌표평면(-6 ~ 6) 밖으로는 이동할 수 없어요.'
    return
  }
  statusMsg.value = ''
  history.value.push(currentPts.value.map((p) => [...p]))
  currentPts.value = next
  moves.value += 1

  if (normalizeKey(currentPts.value) === normalizeKey(stage.value.target)) {
    cleared.value = true
    statusMsg.value = `📐 완벽 일치! ${moves.value}번의 변환으로 목표 도형에 겹쳤어요!`
    emit('record', { game: 'geo', stage: stageNum.value })
  }
}

function undo() {
  if (cleared.value || history.value.length === 0) return
  currentPts.value = history.value.pop()
  moves.value = Math.max(0, moves.value - 1)
  statusMsg.value = ''
}

function toX(x) {
  return ((x + RANGE) / (RANGE * 2)) * VIEW_SIZE
}

function toY(y) {
  return ((RANGE - y) / (RANGE * 2)) * VIEW_SIZE
}

function toPolygon(pts) {
  return pts.map(([x, y]) => `${toX(x).toFixed(1)},${toY(y).toFixed(1)}`).join(' ')
}

const gridLines = computed(() => {
  const arr = []
  for (let i = -RANGE; i <= RANGE; i++) arr.push({ v: i, x: toX(i), y: toY(i) })
  return arr
})
</script>

<template>
  <div class="geo-wrap">
    <div class="game-top">
      <div>
        <span class="stage-pill">{{ stage.title }}</span>
        <h2 class="game-title">도형 변환 랩 (Geo Transform)</h2>
        <p class="game-desc">
          파란 삼각형에 평행이동·대칭·회전을 조합해 점선으로 표시된 목표 삼각형과 정확히 겹쳐보세요.
        </p>
      </div>
      <div class="move-box">
        <span>변환 횟수</span>
        <strong>{{ moves }}회</strong>
      </div>
    </div>

    <div class="geo-layout">
      <div class="plane-card">
        <svg :viewBox="`0 0 ${VIEW_SIZE} ${VIEW_SIZE}`" class="plane-svg" role="img" aria-label="도형 변환 좌표평면">
          <g>
            <line v-for="g in gridLines" :key="`x-${g.v}`" :x1="g.x" y1="0" :x2="g.x" :y2="VIEW_SIZE"
              :class="g.v === 0 ? 'axis-line' : 'grid-line'" />
            <line v-for="g in gridLines" :key="`y-${g.v}`" x1="0" :y1="g.y" :x2="VIEW_SIZE" :y2="g.y"
              :class="g.v === 0 ? 'axis-line' : 'grid-line'" />
          </g>
          <g>
            <template v-for="g in gridLines" :key="`t-${g.v}`">
              <text v-if="g.v !== 0 && g.v % 2 === 0 && Math.abs(g.v) < RANGE" :x="g.x" :y="toY(0) + 13"
                text-anchor="middle" class="tick-text">{{ g.v }}</text>
              <text v-if="g.v !== 0 && g.v % 2 === 0 && Math.abs(g.v) < RANGE" :x="toX(0) - 8" :y="g.y + 4"
                text-anchor="end" class="tick-text">{{ g.v }}</text>
            </template>
          </g>
          <polygon :points="toPolygon(stage.target)" class="poly-target" />
          <polygon :points="toPolygon(currentPts)" class="poly-player" :class="{ 'is-hit': cleared }" />
          <circle v-for="(pt, i) in currentPts" :key="i" :cx="toX(pt[0])" :cy="toY(pt[1])" r="4" class="v-dot" />
        </svg>
        <div class="legend">
          <span><i class="sw sw-t"></i> 목표 도형</span>
          <span><i class="sw sw-p"></i> 내 도형</span>
        </div>
      </div>

      <div class="ops-panel">
        <div class="coords-box">
          <span>현재 꼭짓점</span>
          <strong>{{currentPts.map(([x, y]) => `(${x}, ${y})`).join(' · ')}}</strong>
        </div>

        <div class="op-group">
          <span class="op-label">평행이동</span>
          <div class="op-grid-4">
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('dx-')">←
              x-1</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('dx+')">x+1
              →</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('dy+')">↑
              y+1</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('dy-')">↓
              y-1</button>
          </div>
        </div>

        <div class="op-group">
          <span class="op-label">대칭 · 회전 이동</span>
          <div class="op-grid-2">
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('rx')">x축 대칭 (x,
              -y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('ry')">y축 대칭 (-x,
              y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('ro')">원점 대칭 (-x,
              -y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('rot90')">↺ 원점 90°
              회전</button>
          </div>
        </div>

        <p v-if="showHint" class="hint-box">💡 {{ stage.hint }}</p>
        <p v-if="statusMsg" class="status-box" :class="cleared ? 'sb-ok' : 'sb-warn'">{{ statusMsg }}</p>

        <div class="foot-actions">
          <button v-if="cleared" type="button" class="btn btn-primary btn-block" @click="loadStage(stageNum + 1)">
            다음 스테이지 (Stage {{ stageNum + 1 }}) →
          </button>
          <div class="op-grid-3">
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared || !history.length"
              @click="undo">되돌리기</button>
            <button type="button" class="btn btn-secondary btn-sm" @click="loadStage(stageNum)">초기화</button>
            <button type="button" class="btn btn-secondary btn-sm" @click="showHint = !showHint">💡 힌트</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.geo-wrap {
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
  background: var(--color-warn-bg);
  color: var(--color-warn);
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

.move-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 92px;
  padding: 8px 14px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.move-box span {
  font-size: 11.5px;
  color: var(--color-text-sub);
  font-weight: 700;
}

.move-box strong {
  font-size: 19px;
  font-weight: 900;
  color: var(--color-primary);
}

.geo-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(260px, 0.95fr);
  gap: 18px;
  align-items: start;
}

.plane-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 14px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #ffffff;
}

.plane-svg {
  width: 100%;
  max-width: 400px;
  margin: 0 auto;
  display: block;
  border-radius: 10px;
  background: #fafcff;
  border: 1px solid var(--color-border);
}

.grid-line {
  stroke: #e2e8f0;
  stroke-width: 1;
}

.axis-line {
  stroke: #64748b;
  stroke-width: 1.7;
}

.tick-text {
  font-size: 10.5px;
  fill: #64748b;
  font-weight: 600;
}

.poly-target {
  fill: rgba(168, 85, 247, 0.14);
  stroke: #a855f7;
  stroke-width: 2.6;
  stroke-dasharray: 6 4;
}

.poly-player {
  fill: rgba(47, 84, 235, 0.2);
  stroke: #2f54eb;
  stroke-width: 2.8;
}

.poly-player.is-hit {
  fill: rgba(16, 185, 129, 0.24);
  stroke: #10b981;
}

.v-dot {
  fill: #2f54eb;
}

.legend {
  display: flex;
  justify-content: center;
  gap: 16px;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.sw {
  display: inline-block;
  width: 12px;
  height: 12px;
  border-radius: 3px;
  margin-right: 5px;
  vertical-align: -2px;
}

.sw-t {
  background: rgba(168, 85, 247, 0.25);
  border: 1.5px dashed #a855f7;
}

.sw-p {
  background: rgba(47, 84, 235, 0.25);
  border: 1.5px solid #2f54eb;
}

.ops-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #fafcff;
}

.coords-box {
  padding: 11px 14px;
  border-radius: 11px;
  border: 1px solid var(--color-border);
  background: #ffffff;
  text-align: center;
}

.coords-box span {
  display: block;
  font-size: 11px;
  font-weight: 700;
  color: var(--color-text-muted);
  margin-bottom: 3px;
}

.coords-box strong {
  font-size: 14px;
  font-weight: 800;
  color: var(--color-text);
}

.op-group {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.op-label {
  font-size: 12.5px;
  font-weight: 800;
  color: var(--color-text-sub);
}

.op-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
}

.op-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
}

.op-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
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

.status-box {
  margin: 0;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 700;
}

.sb-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
  border: 1px solid #a7f3d0;
}

.sb-warn {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.foot-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.btn-sm {
  min-height: 36px;
  padding: 0 8px;
  font-size: 12.5px;
}

@media (max-width: 820px) {
  .geo-layout {
    grid-template-columns: 1fr;
  }
}
</style>
