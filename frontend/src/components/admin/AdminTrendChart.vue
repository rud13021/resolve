<script setup>
import { computed, ref } from 'vue'

/**
 * 한 지표의 일별 추이 (SVG 선 그래프, 차트 라이브러리 없음).
 *   points: [{ date: '2026-12-10', value: 3 }]  (오래된 날짜 먼저, 연속된 날짜)
 * 지표마다 크기가 달라 한 차트에 겹치지 않고 지표별로 하나씩 그린다. (y 축 하나)
 * 마우스를 올리면 가장 가까운 날의 값을 보여 준다. 화면 읽기 프로그램용으로 같은 값을 표로도 둔다.
 */
const props = defineProps({
  title: { type: String, required: true },
  points: { type: Array, default: () => [] },
  unit: { type: String, default: '' },
})

const WIDTH = 560
const HEIGHT = 180
const PAD = { top: 16, right: 16, bottom: 26, left: 40 }
const plotW = WIDTH - PAD.left - PAD.right
const plotH = HEIGHT - PAD.top - PAD.bottom

/** 보기 좋은 y 축 최댓값과 눈금 (0 부터, 눈금 4칸) */
const scale = computed(() => {
  const max = Math.max(0, ...props.points.map((p) => p.value))
  if (max === 0) return { max: 4, ticks: [0, 1, 2, 3, 4] }
  const rawStep = max / 4
  const magnitude = 10 ** Math.floor(Math.log10(rawStep))
  const step = [1, 2, 5, 10].map((m) => m * magnitude).find((s) => s >= rawStep)
  const niceStep = Math.max(1, step)
  const top = Math.ceil(max / niceStep) * niceStep
  const ticks = []
  for (let v = 0; v <= top; v += niceStep) ticks.push(v)
  return { max: top, ticks }
})

const x = (i) =>
  PAD.left + (props.points.length <= 1 ? plotW / 2 : (i / (props.points.length - 1)) * plotW)
const y = (v) => PAD.top + plotH - (v / scale.value.max) * plotH

const linePath = computed(() =>
  props.points.map((p, i) => `${i === 0 ? 'M' : 'L'}${x(i)},${y(p.value)}`).join(' '),
)

const shortDate = (date) => {
  const [, m, d] = date.split('-')
  return `${Number(m)}/${Number(d)}`
}

/** x 축 날짜 라벨은 6개 안팎만 (겹치지 않게) */
const xLabels = computed(() => {
  const n = props.points.length
  const every = Math.max(1, Math.ceil(n / 6))
  const indexes = []
  for (let i = 0; i < n; i += every) indexes.push(i)
  // 오늘(마지막 날)은 항상 보여 준다. 앞 라벨과 너무 가까우면 앞 라벨을 대신한다.
  if (n > 0 && indexes.at(-1) !== n - 1) {
    if (n - 1 - indexes.at(-1) < every / 2) indexes.pop()
    indexes.push(n - 1)
  }
  return indexes.map((i) => ({ i, label: shortDate(props.points[i].date) }))
})

const total = computed(() => props.points.reduce((sum, p) => sum + p.value, 0))

const hoverIndex = ref(null)
const svgEl = ref(null)

function onMove(event) {
  const rect = svgEl.value.getBoundingClientRect()
  const px = ((event.clientX - rect.left) / rect.width) * WIDTH
  const n = props.points.length
  if (n === 0) return
  const ratio = (px - PAD.left) / plotW
  hoverIndex.value = Math.min(n - 1, Math.max(0, Math.round(ratio * (n - 1))))
}

const hovered = computed(() =>
  hoverIndex.value === null ? null : { ...props.points[hoverIndex.value], i: hoverIndex.value },
)
const tooltipLeft = computed(() => (hovered.value ? (x(hovered.value.i) / WIDTH) * 100 : 0))
</script>

<template>
  <figure class="trend">
    <figcaption class="trend-head">
      <span class="trend-title">{{ title }}</span>
      <span class="trend-total">기간 합계 {{ total.toLocaleString() }}{{ unit }}</span>
    </figcaption>
    <div class="trend-plot">
      <svg
        ref="svgEl"
        :viewBox="`0 0 ${WIDTH} ${HEIGHT}`"
        role="img"
        :aria-label="`${title} 일별 추이`"
        @mousemove="onMove"
        @mouseleave="hoverIndex = null"
      >
        <g class="grid">
          <g v-for="tick in scale.ticks" :key="tick">
            <line :x1="PAD.left" :x2="WIDTH - PAD.right" :y1="y(tick)" :y2="y(tick)" />
            <text :x="PAD.left - 8" :y="y(tick)" text-anchor="end" dominant-baseline="middle">
              {{ tick.toLocaleString() }}
            </text>
          </g>
        </g>
        <g class="x-axis">
          <text
            v-for="item in xLabels"
            :key="item.i"
            :x="x(item.i)"
            :y="HEIGHT - 6"
            text-anchor="middle"
          >
            {{ item.label }}
          </text>
        </g>
        <line
          v-if="hovered"
          class="crosshair"
          :x1="x(hovered.i)"
          :x2="x(hovered.i)"
          :y1="PAD.top"
          :y2="PAD.top + plotH"
        />
        <path :d="linePath" class="line" />
        <circle v-if="hovered" class="marker" :cx="x(hovered.i)" :cy="y(hovered.value)" r="4.5" />
        <!-- 마우스 영역 (선보다 넓게) -->
        <rect :x="PAD.left" :y="PAD.top" :width="plotW" :height="plotH" fill="transparent" />
      </svg>
      <div v-if="hovered" class="tooltip" :style="{ left: `${tooltipLeft}%` }" aria-hidden="true">
        <span class="tooltip-date">{{ hovered.date }}</span>
        <strong>{{ hovered.value.toLocaleString() }}{{ unit }}</strong>
      </div>
    </div>
    <table class="sr-only">
      <caption>
        {{
          title
        }}
        일별 값
      </caption>
      <thead>
        <tr>
          <th scope="col">날짜</th>
          <th scope="col">값</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="point in points" :key="point.date">
          <td>{{ point.date }}</td>
          <td>{{ point.value }}</td>
        </tr>
      </tbody>
    </table>
  </figure>
</template>

<style scoped>
.trend {
  margin: 0;
  min-width: 0;
}

.trend-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 6px;
}

.trend-title {
  font-size: 14px;
  font-weight: 700;
}

.trend-total {
  color: var(--color-text-sub);
  font-size: 12.5px;
  font-variant-numeric: tabular-nums;
}

.trend-plot {
  position: relative;
}

svg {
  display: block;
  width: 100%;
  height: auto;
  overflow: visible;
}

.grid line {
  stroke: var(--color-border);
  stroke-width: 1;
}

.grid text,
.x-axis text {
  fill: var(--color-text-muted);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.line {
  fill: none;
  stroke: var(--color-primary);
  stroke-width: 2;
  stroke-linejoin: round;
  stroke-linecap: round;
}

.crosshair {
  stroke: var(--color-border-strong);
  stroke-width: 1;
  stroke-dasharray: 3 3;
}

.marker {
  fill: var(--color-primary);
  stroke: var(--color-surface);
  stroke-width: 2;
}

.tooltip {
  position: absolute;
  top: -6px;
  transform: translateX(-50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  box-shadow: var(--shadow-sm);
  color: var(--color-text);
  font-size: 12.5px;
  white-space: nowrap;
  pointer-events: none;
}

.tooltip-date {
  color: var(--color-text-sub);
  font-size: 11.5px;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>
