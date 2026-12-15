<script setup>
import { computed, reactive, ref } from 'vue'

const emit = defineEmits(['record'])

const VIEW_SIZE = 440
const RANGE = 8 // x, y in [-8, 8]

const PRESET_STAGES = [
  {
    type: 'linear',
    title: 'Stage 1 · 일차함수 기울기와 절편',
    target: { a: 2, p: 0, q: -1 }, // y = 2x - 1
    hint: 'y축과 만나는 점(y절편)을 먼저 맞추고, x가 1 커질 때 y가 얼마나 오르는지 보세요.',
  },
  {
    type: 'linear',
    title: 'Stage 2 · 음의 기울기 직선',
    target: { a: -0.5, p: 0, q: 3 }, // y = -0.5x + 3
    hint: '오른쪽 아래로 내려가는 직선이에요. x가 2 증가할 때 y가 1 감소합니다.',
  },
  {
    type: 'quadratic',
    title: 'Stage 3 · 이차함수 평행이동',
    target: { a: 1, p: 2, q: -3 }, // y = (x - 2)^2 - 3
    hint: '포물선의 꼭짓점 좌표를 읽으면 p와 q가 바로 결정됩니다!',
  },
  {
    type: 'quadratic',
    title: 'Stage 4 · 위로 볼록한 포물선',
    target: { a: -1, p: -2, q: 4 }, // y = -(x + 2)^2 + 4
    hint: '위로 볼록하므로 a < 0 입니다. 꼭짓점은 (-2, 4)에 있어요.',
  },
  {
    type: 'quadratic',
    title: 'Stage 5 · 폭이 넓은 포물선',
    target: { a: 0.5, p: -1, q: -2 }, // y = 0.5(x + 1)^2 - 2
    hint: '꼭짓점에서 x가 2만큼 떨어질 때 y가 2 올라가요 (a · 2² = 2).',
  },
  {
    type: 'abs',
    title: 'Stage 6 · 절댓값 V-그래프',
    target: { a: -1.5, p: 1, q: 5 }, // y = -1.5|x - 1| + 5
    hint: '뾰족한 꼭짓점 (p, q)를 맞춘 뒤 양쪽 직선의 기울기 크기 |a|를 조절하세요.',
  },
]

const stageNum = ref(1)
const clearedCount = ref(0)
const showHint = ref(false)
const stageCleared = ref(false)
const resultMsg = ref('')

const stage = ref({ ...PRESET_STAGES[0] })

const player = reactive({
  a: 1,
  p: 0,
  q: 0,
})

function randomChoice(arr) {
  return arr[Math.floor(Math.random() * arr.length)]
}

function buildRandomStage(num) {
  const type = randomChoice(['linear', 'quadratic', 'abs'])
  if (type === 'linear') {
    const a = randomChoice([-2, -1.5, -1, -0.5, 0.5, 1, 1.5, 2])
    const q = randomChoice([-4, -3, -2, -1, 0, 1, 2, 3, 4])
    return {
      type,
      title: `Stage ${num} · 랜덤 일차함수`,
      target: { a, p: 0, q },
      hint: `y절편은 (0, ${q})이고, 기울기의 부호는 ${a > 0 ? '양수(+)' : '음수(-)'}입니다.`,
    }
  }
  if (type === 'quadratic') {
    const a = randomChoice([-1.5, -1, -0.5, 0.5, 1, 1.5])
    const p = randomChoice([-3, -2, -1, 0, 1, 2, 3])
    const q = randomChoice([-4, -3, -2, -1, 1, 2, 3, 4])
    return {
      type,
      title: `Stage ${num} · 랜덤 이차함수`,
      target: { a, p, q },
      hint: `꼭짓점 좌표는 (${p}, ${q})이고, ${a > 0 ? '아래로 볼록' : '위로 볼록'}합니다.`,
    }
  }
  const a = randomChoice([-2, -1.5, -1, -0.5, 0.5, 1, 1.5, 2])
  const p = randomChoice([-3, -2, -1, 0, 1, 2, 3])
  const q = randomChoice([-4, -2, -1, 1, 2, 4])
  return {
    type,
    title: `Stage ${num} · 랜덤 절댓값 함수`,
    target: { a, p, q },
    hint: `꺾이는 꼭짓점이 (${p}, ${q})에 있고, ${a > 0 ? 'V자(위)' : '역V자(아래)'} 모양입니다.`,
  }
}

function loadStage(num) {
  stageNum.value = num
  stage.value = num <= PRESET_STAGES.length ? PRESET_STAGES[num - 1] : buildRandomStage(num)
  player.a = stage.value.target.a > 0 ? -1 : 1
  player.p = 0
  player.q = 0
  showHint.value = false
  stageCleared.value = false
  resultMsg.value = ''
}

function evalFn(type, params, x) {
  if (type === 'linear') return params.a * x + params.q
  if (type === 'quadratic') return params.a * (x - params.p) ** 2 + params.q
  return params.a * Math.abs(x - params.p) + params.q
}

function toSvgX(x) {
  return ((x + RANGE) / (RANGE * 2)) * VIEW_SIZE
}

function toSvgY(y) {
  return ((RANGE - y) / (RANGE * 2)) * VIEW_SIZE
}

function buildSvgPath(type, params) {
  const step = 0.16
  let d = ''
  let penDown = false

  for (let x = -RANGE; x <= RANGE + 0.001; x += step) {
    const y = evalFn(type, params, x)
    if (y < -RANGE - 3 || y > RANGE + 3) {
      penDown = false
      continue
    }
    const sx = toSvgX(x).toFixed(1)
    const sy = toSvgY(y).toFixed(1)
    d += penDown ? ` L ${sx} ${sy}` : ` M ${sx} ${sy}`
    penDown = true
  }
  return d.trim()
}

const targetPath = computed(() => buildSvgPath(stage.value.type, stage.value.target))
const playerPath = computed(() => buildSvgPath(stage.value.type, player))

// 목표 그래프 위 별(★) 체크포인트 3개
const checkpoints = computed(() => {
  const { type, target } = stage.value
  const xs =
    type === 'linear' ? [-2, 0, 2] : [target.p - 2, target.p, target.p + 2]
  return xs
    .map((x) => ({ x, y: evalFn(type, target, x) }))
    .filter((pt) => Math.abs(pt.x) <= RANGE - 0.5 && Math.abs(pt.y) <= RANGE - 0.5)
})

const gridLines = computed(() => {
  const lines = []
  for (let i = -RANGE; i <= RANGE; i++) {
    lines.push({ val: i, posX: toSvgX(i), posY: toSvgY(i) })
  }
  return lines
})

const accuracyPct = computed(() => {
  const { type, target } = stage.value
  const sampleXs = [-3, -2, -1, 0, 1, 2, 3]
  let sqErr = 0
  for (const x of sampleXs) {
    const diff = evalFn(type, player, x) - evalFn(type, target, x)
    sqErr += diff * diff
  }
  const rmse = Math.sqrt(sqErr / sampleXs.length)
  return Math.max(0, Math.min(100, Math.round(100 * Math.exp(-rmse * 0.45))))
})

const isExactMatch = computed(() => {
  const t = stage.value.target
  const aOk = Math.abs(player.a - t.a) < 1e-6
  const qOk = Math.abs(player.q - t.q) < 1e-6
  const pOk = stage.value.type === 'linear' || Math.abs(player.p - t.p) < 1e-6
  return aOk && pOk && qOk
})

function formatCoef(a) {
  if (a === 1) return ''
  if (a === -1) return '-'
  return String(a)
}

function formatShift(p) {
  if (p === 0) return 'x'
  return p > 0 ? `(x - ${p})` : `(x + ${Math.abs(p)})`
}

function formatConst(q) {
  if (q === 0) return ''
  return q > 0 ? ` + ${q}` : ` - ${Math.abs(q)}`
}

const playerFormulaText = computed(() => {
  const { a, p, q } = player
  if (stage.value.type === 'linear') {
    if (a === 0) return `y = ${q}`
    return `y = ${formatCoef(a)}x${formatConst(q)}`
  }
  if (stage.value.type === 'quadratic') {
    if (a === 0) return `y = ${q}`
    const base = p === 0 ? 'x²' : `${formatShift(p)}²`
    return `y = ${formatCoef(a)}${base}${formatConst(q)}`
  }
  if (a === 0) return `y = ${q}`
  const inner = p === 0 ? '|x|' : `|x ${p > 0 ? '-' : '+'} ${Math.abs(p)}|`
  return `y = ${formatCoef(a)}${inner}${formatConst(q)}`
})

function checkAim() {
  if (isExactMatch.value) {
    stageCleared.value = true
    clearedCount.value += 1
    resultMsg.value = `🎯 명중! ${playerFormulaText.value} 그래프를 완벽하게 일치시켰어요!`
    emit('record', { game: 'graph', stage: stageNum.value })
  } else {
    resultMsg.value = `아직 조금 어긋났어요 (일치도 ${accuracyPct.value}%). 별(★) 3개를 모두 통과하게 맞춰보세요!`
  }
}
</script>

<template>
  <div class="graph-wrap">
    <div class="game-top">
      <div>
        <span class="stage-pill">{{ stage.title }}</span>
        <h2 class="game-title">함수 그래프 저격수 (Graph Lab)</h2>
        <p class="game-desc">
          점선으로 표시된 목표 그래프와 ★ 포인트를 보고 계수 슬라이더를 맞춰 곡선을 겹쳐보세요.
        </p>
      </div>
      <div class="acc-box" :class="{ 'is-perfect': isExactMatch }">
        <span class="acc-label">실시간 일치도</span>
        <strong>{{ isExactMatch ? '100%' : `${accuracyPct}%` }}</strong>
      </div>
    </div>

    <div class="graph-layout">
      <!-- 좌측: SVG 좌표평면 -->
      <div class="plane-card">
        <svg :viewBox="`0 0 ${VIEW_SIZE} ${VIEW_SIZE}`" class="plane-svg" role="img" aria-label="함수 좌표평면">
          <!-- 격자 -->
          <g class="grid-group">
            <line v-for="g in gridLines" :key="`gx-${g.val}`" :x1="g.posX" y1="0" :x2="g.posX" :y2="VIEW_SIZE"
              :class="g.val === 0 ? 'axis-line' : 'grid-line'" />
            <line v-for="g in gridLines" :key="`gy-${g.val}`" x1="0" :y1="g.posY" :x2="VIEW_SIZE" :y2="g.posY"
              :class="g.val === 0 ? 'axis-line' : 'grid-line'" />
          </g>

          <!-- 축 눈금 (짝수) -->
          <g class="ticks">
            <template v-for="g in gridLines" :key="`tk-${g.val}`">
              <text v-if="g.val !== 0 && g.val % 2 === 0 && Math.abs(g.val) < RANGE" :x="g.posX" :y="toSvgY(0) + 14"
                text-anchor="middle" class="tick-text">
                {{ g.val }}
              </text>
              <text v-if="g.val !== 0 && g.val % 2 === 0 && Math.abs(g.val) < RANGE" :x="toSvgX(0) - 9" :y="g.posY + 4"
                text-anchor="end" class="tick-text">
                {{ g.val }}
              </text>
            </template>
            <text :x="VIEW_SIZE - 12" :y="toSvgY(0) - 8" class="axis-label">x</text>
            <text :x="toSvgX(0) + 10" y="15" class="axis-label">y</text>
          </g>

          <!-- 목표 곡선 (점선) -->
          <path :d="targetPath" class="curve-target" />

          <!-- 체크포인트 별 -->
          <g v-for="(pt, idx) in checkpoints" :key="idx">
            <circle :cx="toSvgX(pt.x)" :cy="toSvgY(pt.y)" r="7" class="cp-ring" :class="{ 'cp-hit': isExactMatch }" />
            <circle :cx="toSvgX(pt.x)" :cy="toSvgY(pt.y)" r="3.2" class="cp-dot" :class="{ 'cp-hit': isExactMatch }" />
          </g>

          <!-- 플레이어 곡선 (실선) -->
          <path :d="playerPath" class="curve-player" :class="{ 'is-hit': isExactMatch }" />
        </svg>

        <div class="plane-legend">
          <span><i class="ln ln-target"></i> 목표 함수</span>
          <span><i class="ln ln-player"></i> 내 함수</span>
        </div>
      </div>

      <!-- 우측: 수식 컨트롤 패널 -->
      <div class="control-panel">
        <div class="formula-display">
          <span class="formula-kicker">내 함수식</span>
          <strong class="formula-text">{{ playerFormulaText }}</strong>
        </div>

        <div class="slider-group">
          <label class="slider-row">
            <div class="slider-head">
              <span>
                <strong>a</strong>
                <small>{{ stage.type === 'linear' ? ' (기울기)' : ' (폭 · 볼록 방향)' }}</small>
              </span>
              <strong>{{ player.a }}</strong>
            </div>
            <input v-model.number="player.a" type="range" min="-2" max="2" step="0.5" :disabled="stageCleared" />
          </label>

          <label v-if="stage.type !== 'linear'" class="slider-row">
            <div class="slider-head">
              <span><strong>p</strong><small> (x축 평행이동)</small></span>
              <strong>{{ player.p }}</strong>
            </div>
            <input v-model.number="player.p" type="range" min="-5" max="5" step="1" :disabled="stageCleared" />
          </label>

          <label class="slider-row">
            <div class="slider-head">
              <span>
                <strong>{{ stage.type === 'linear' ? 'b' : 'q' }}</strong>
                <small>{{ stage.type === 'linear' ? ' (y절편)' : ' (y축 평행이동)' }}</small>
              </span>
              <strong>{{ player.q }}</strong>
            </div>
            <input v-model.number="player.q" type="range" min="-6" max="6" step="1" :disabled="stageCleared" />
          </label>
        </div>

        <p v-if="showHint" class="hint-box">💡 {{ stage.hint }}</p>
        <p v-if="resultMsg" class="result-box" :class="stageCleared ? 'rb-ok' : 'rb-try'" role="status">
          {{ resultMsg }}
        </p>

        <div class="control-actions">
          <button v-if="!stageCleared" type="button" class="btn btn-primary btn-block" @click="checkAim">
            🎯 조준 확인
          </button>
          <button v-else type="button" class="btn btn-ai btn-block" @click="loadStage(stageNum + 1)">
            다음 스테이지 (Stage {{ stageNum + 1 }}) →
          </button>

          <div class="sub-actions">
            <button type="button" class="btn btn-secondary btn-sm" @click="showHint = !showHint">
              {{ showHint ? '힌트 숨기기' : '💡 힌트 보기' }}
            </button>
            <button type="button" class="btn btn-secondary btn-sm" @click="loadStage(stageNum)">
              초기화
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.graph-wrap {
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

.acc-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 108px;
  padding: 9px 14px;
  border-radius: 12px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
}

.acc-box.is-perfect {
  border-color: #6ee7b7;
  background: #ecfdf5;
}

.acc-label {
  font-size: 11.5px;
  font-weight: 700;
  color: var(--color-text-sub);
}

.acc-box strong {
  font-size: 20px;
  font-weight: 900;
  color: var(--color-primary);
  font-variant-numeric: tabular-nums;
}

.acc-box.is-perfect strong {
  color: var(--color-success);
}

.graph-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(260px, 0.85fr);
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
  max-width: 440px;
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
  stroke-width: 1.8;
}

.tick-text {
  font-size: 10.5px;
  fill: #64748b;
  font-weight: 600;
}

.axis-label {
  font-size: 12.5px;
  font-weight: 800;
  fill: #334155;
  font-style: italic;
}

.curve-target {
  fill: none;
  stroke: #a855f7;
  stroke-width: 3;
  stroke-dasharray: 7 5;
  stroke-linecap: round;
}

.curve-player {
  fill: none;
  stroke: #2f54eb;
  stroke-width: 3.2;
  stroke-linecap: round;
}

.curve-player.is-hit {
  stroke: #10b981;
}

.cp-ring {
  fill: rgba(245, 158, 11, 0.22);
  stroke: #f59e0b;
  stroke-width: 1.5;
}

.cp-dot {
  fill: #f59e0b;
}

.cp-ring.cp-hit {
  fill: rgba(16, 185, 129, 0.24);
  stroke: #10b981;
}

.cp-dot.cp-hit {
  fill: #10b981;
}

.plane-legend {
  display: flex;
  justify-content: center;
  gap: 16px;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.ln {
  display: inline-block;
  width: 18px;
  height: 0;
  margin-right: 5px;
  vertical-align: middle;
}

.ln-target {
  border-top: 3px dashed #a855f7;
}

.ln-player {
  border-top: 3px solid #2f54eb;
}

.control-panel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #fafcff;
}

.formula-display {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--color-primary-border);
  background: #ffffff;
  text-align: center;
}

.formula-kicker {
  display: block;
  font-size: 11px;
  font-weight: 800;
  color: var(--color-text-muted);
  margin-bottom: 4px;
}

.formula-text {
  font-size: 21px;
  font-weight: 900;
  color: var(--color-primary);
  font-family: 'Cambria Math', 'Times New Roman', serif;
  letter-spacing: 0.02em;
}

.slider-group {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.slider-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.slider-head {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
}

.slider-head small {
  color: var(--color-text-sub);
  font-weight: 500;
}

.slider-row input[type='range'] {
  width: 100%;
  accent-color: var(--color-primary);
  cursor: pointer;
}

.hint-box {
  margin: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--color-warn-bg);
  color: var(--color-warn);
  font-size: 13px;
  line-height: 1.5;
  font-weight: 600;
}

.result-box {
  margin: 0;
  padding: 11px 12px;
  border-radius: 10px;
  font-size: 13.5px;
  font-weight: 700;
}

.rb-ok {
  background: var(--color-success-bg);
  color: var(--color-success);
  border: 1px solid #a7f3d0;
}

.rb-try {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.control-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sub-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.btn-ai {
  background: linear-gradient(135deg, #2f54eb 0%, #6d28d9 100%);
  color: #ffffff;
}

.btn-sm {
  min-height: 36px;
  font-size: 13px;
}

@media (max-width: 820px) {
  .graph-layout {
    grid-template-columns: 1fr;
  }
}
</style>
