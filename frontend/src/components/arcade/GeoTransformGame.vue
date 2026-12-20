<script setup>
import { computed, ref } from 'vue'

const emit = defineEmits(['record'])

const VIEW_SIZE = 400
const RANGE = 6

const SHAPES = {
  triangle: {
    name: '직각삼각형',
    pts: [[0, 0], [2, 0], [0, 2]],
  },
  trapezoid: {
    name: '직각사다리꼴',
    pts: [[1, 1], [4, 1], [3, 3], [1, 3]],
  },
  lshape: {
    name: 'ㄱ자 육각형',
    pts: [[1, 1], [4, 1], [4, 2], [2, 2], [2, 5], [1, 5]],
  },
  pentagon: {
    name: '깃발형 오각형',
    pts: [[1, 1], [4, 1], [4, 2], [2, 4], [1, 3]],
  },
}

const PRESET_STAGES = [
  {
    level: '입문',
    shapeName: '직각삼각형',
    title: 'Stage 1 · 평행이동 기초',
    start: [[0, 0], [2, 0], [0, 2]],
    target: [[2, 1], [4, 1], [2, 3]],
    par: 3,
    hint: 'x축 방향으로 +2, y축 방향으로 +1 평행이동해 보세요.',
  },
  {
    level: '입문',
    shapeName: '직각삼각형',
    title: 'Stage 2 · x축 대칭 + 이동',
    start: [[1, 1], [3, 1], [1, 3]],
    target: [[-1, -1], [1, -1], [-1, -3]],
    par: 3,
    hint: '먼저 x축 대칭(y 부호 반전)을 한 뒤 왼쪽으로 2칸 이동해 보세요.',
  },
  {
    level: '초급',
    shapeName: '직각사다리꼴',
    title: 'Stage 3 · 사다리꼴 y축 대칭',
    start: [[1, 1], [4, 1], [3, 3], [1, 3]],
    target: [[-1, -1], [-4, -1], [-3, 1], [-1, 1]],
    par: 3,
    hint: 'y축 대칭으로 좌우를 뒤집은 뒤 아래로 2칸 내려보세요.',
  },
  {
    level: '초급',
    shapeName: '직각사다리꼴',
    title: 'Stage 4 · 사다리꼴 반시계 90° 회전',
    start: [[1, 1], [4, 1], [3, 3], [1, 3]],
    target: [[0, 1], [0, 4], [-2, 3], [-2, 1]],
    par: 2,
    hint: '원점 기준 반시계 90° 회전 (x, y) → (-y, x) 후 오른쪽으로 1칸 이동하세요.',
  },
  {
    level: '중급',
    shapeName: 'ㄱ자 육각형',
    title: 'Stage 5 · 직선 y = x 대칭 해금',
    start: [[1, 1], [4, 1], [4, 2], [2, 2], [2, 5], [1, 5]],
    target: [[1, 0], [1, 3], [2, 3], [2, 1], [5, 1], [5, 0]],
    par: 2,
    hint: '대각선 점선(y = x) 대칭을 누르면 가로·세로 길이가 바뀐 뒤 아래로 1칸만 내리면 됩니다!',
  },
  {
    level: '중급',
    shapeName: '깃발형 오각형',
    title: 'Stage 6 · 시계 90° 회전 + 평행이동',
    start: [[1, 1], [4, 1], [4, 2], [2, 4], [1, 3]],
    target: [[-1, 0], [-1, -3], [0, -3], [2, -1], [1, 0]],
    par: 4,
    hint: '시계 90° 회전 (x, y) → (y, -x) 후 왼쪽으로 2칸, 위로 1칸 이동해 보세요.',
  },
]

const INVERSE_OP = {
  'dx+': 'dx-',
  'dx-': 'dx+',
  'dy+': 'dy-',
  'dy-': 'dy+',
  rx: 'rx',
  ry: 'ry',
  ro: 'ro',
  ryx: 'ryx',
  rot90: 'rot-90',
  'rot-90': 'rot90',
}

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
    case 'ryx': return pts.map(([x, y]) => [y, x])
    case 'rot90': return pts.map(([x, y]) => [-y, x])
    case 'rot-90': return pts.map(([x, y]) => [y, -x])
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
  const shapeOrder = [SHAPES.trapezoid, SHAPES.lshape, SHAPES.pentagon, SHAPES.triangle]
  const chosen = shapeOrder[(num - 7) % shapeOrder.length]
  const stepTarget = num <= 8 ? 3 : num <= 11 ? 4 : 5
  const levelLabel = stepTarget === 3 ? '중급' : stepTarget === 4 ? '고급' : '마스터'
  const isoOps = ['rx', 'ry', 'ro', 'ryx', 'rot90', 'rot-90']
  const shiftOps = ['dx+', 'dx-', 'dy+', 'dy-']

  for (let tries = 0; tries < 80; tries++) {
    let pts = chosen.pts.map((p) => [...p])
    const steps = []
    let lastOp = ''

    for (let k = 0; k < stepTarget; k++) {
      // 초반 단계에는 대칭/회전을 우선 섞고, 후반에는 평행이동을 조합
      const pool = k < Math.ceil(stepTarget / 2) ? isoOps : [...isoOps, ...shiftOps]
      const candidates = pool.filter((op) => op !== INVERSE_OP[lastOp])
      const op = candidates[Math.floor(Math.random() * candidates.length)]
      const next = applyOp(pts, op)
      if (inBounds(next)) {
        pts = next
        steps.push(op)
        lastOp = op
      }
    }

    if (steps.length >= 2 && normalizeKey(pts) !== normalizeKey(chosen.pts)) {
      return {
        level: levelLabel,
        shapeName: chosen.name,
        title: `Stage ${num} · ${chosen.name} 복합 변환`,
        start: chosen.pts,
        target: pts,
        par: steps.length,
        hint: `대칭·회전(y=x 대칭 포함)으로 도형 방향을 먼저 맞춘 뒤 평행이동하세요. (${steps.length}회 이내 가능)`,
      }
    }
  }
  return PRESET_STAGES[4]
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
    const perfect = moves.value <= stage.value.par
    statusMsg.value = perfect
      ? `⭐ 퍼펙트 클리어! 목표(${stage.value.par}회) 이내인 ${moves.value}회 만에 일치시켰어요!`
      : `📐 클리어! ${moves.value}번의 변환으로 목표 도형에 겹쳤어요! (최소 목표: ${stage.value.par}회)`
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
        <div class="pill-row">
          <span class="stage-pill">{{ stage.title }}</span>
          <span class="level-pill">{{ stage.level }} · {{ stage.shapeName }}</span>
        </div>
        <h2 class="game-title">도형 변환 랩 (Geo Transform)</h2>
        <p class="game-desc">
          파란 도형에 평행이동·대칭(x/y축·원점·y=x)·90° 회전을 조합해 목표 도형과 정확히 겹쳐보세요.
        </p>
      </div>
      <div class="move-box">
        <span>변환 / 목표</span>
        <strong>{{ moves }} / {{ stage.par }}회</strong>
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
          <!-- y = x 대칭 보조선 -->
          <line :x1="toX(-RANGE)" :y1="toY(-RANGE)" :x2="toX(RANGE)" :y2="toY(RANGE)" class="diag-line" />
          <text :x="VIEW_SIZE - 34" y="18" class="diag-label">y=x</text>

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
          <circle v-for="(pt, i) in currentPts" :key="i" :cx="toX(pt[0])" :cy="toY(pt[1])" r="3.6" class="v-dot" />
        </svg>
        <div class="legend">
          <span><i class="sw sw-t"></i> 목표 도형</span>
          <span><i class="sw sw-p"></i> 내 도형</span>
          <span><i class="sw sw-d"></i> y=x 대칭축</span>
        </div>
      </div>

      <div class="ops-panel">
        <div class="coords-box">
          <span>현재 꼭짓점 ({{ currentPts.length }}개)</span>
          <strong>{{currentPts.map(([x, y]) => `(${x},${y})`).join(' · ')}}</strong>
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
          <span class="op-label">대칭 이동</span>
          <div class="op-grid-2">
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('rx')">x축 대칭 (x,
              -y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('ry')">y축 대칭 (-x,
              y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('ro')">원점 대칭 (-x,
              -y)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('ryx')">y=x 대칭 (y,
              x)</button>
          </div>
        </div>

        <div class="op-group">
          <span class="op-label">원점 회전 이동</span>
          <div class="op-grid-2">
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('rot90')">↺ 반시계 90°
              (-y, x)</button>
            <button type="button" class="btn btn-secondary btn-sm" :disabled="cleared" @click="runOp('rot-90')">↻ 시계 90°
              (y, -x)</button>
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

.pill-row {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.stage-pill {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 11.5px;
  font-weight: 800;
}

.level-pill {
  display: inline-block;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 11.5px;
  font-weight: 700;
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
  min-width: 108px;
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
  font-size: 18px;
  font-weight: 900;
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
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

.diag-line {
  stroke: #cbd5e1;
  stroke-width: 1.4;
  stroke-dasharray: 4 4;
}

.diag-label {
  font-size: 10.5px;
  fill: #94a3b8;
  font-weight: 700;
  font-style: italic;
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
  gap: 14px;
  flex-wrap: wrap;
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

.sw-d {
  height: 0;
  border-top: 2px dashed #94a3b8;
  vertical-align: middle;
}

.ops-panel {
  display: flex;
  flex-direction: column;
  gap: 13px;
  padding: 18px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #fafcff;
}

.coords-box {
  padding: 10px 12px;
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
  font-size: 13px;
  font-weight: 800;
  color: var(--color-text);
  word-break: keep-all;
}

.op-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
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
