<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps({
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['change'])

const LOGICAL_WIDTH = 960
const INITIAL_HEIGHT = 440
const MAX_HEIGHT = 1040
const HEIGHT_STEP = 200
const RENDER_SCALE = 1.5 // 1440px 내부 해상도 (Retina 선명도 + Vision API 2000px 이내)

const PEN_COLORS = [
  { label: '검정', value: '#111827' },
  { label: '파랑', value: '#1d4ed8' },
  { label: '빨강', value: '#dc2626' },
]

const PEN_SIZES = [
  { label: '가늘게', value: 2.6 },
  { label: '보통', value: 4.4 },
  { label: '굵게', value: 7.5 },
]

const MATH_SYMBOLS = [
  'x',
  'y',
  '=',
  '+',
  '-',
  '×',
  '÷',
  '±',
  '²',
  '³',
  '√',
  '/',
  '(',
  ')',
  '≤',
  '≥',
  '≠',
  'π',
  '°',
  '∠',
  '⇒',
  '∴',
]

const canvasRef = ref(null)
const mathInputRef = ref(null)

const logicalHeight = ref(INITIAL_HEIGHT)
const tool = ref('pen') // 'pen' | 'eraser'
const penColor = ref('#111827')
const penSize = ref(4.4)
const paperStyle = ref('grid') // 'grid' | 'lined' | 'blank'
const mathLineInput = ref('')

// 벡터 액션 히스토리 (Undo/Redo, 공간 확장, 순백 PNG Export를 손실 없이 처리)
const actions = ref([])
const redoStack = ref([])
const isDrawing = ref(false)
let activeStroke = null
let activePointerId = null

const hasContent = computed(() => actions.value.length > 0)
const canUndo = computed(() => actions.value.length > 0)
const canRedo = computed(() => redoStack.value.length > 0)
const canExpand = computed(() => logicalHeight.value < MAX_HEIGHT)

function notifyChange() {
  emit('change', actions.value.length > 0)
}

function getLogicalPoint(event) {
  const canvas = canvasRef.value
  const rect = canvas.getBoundingClientRect()
  const scaleX = LOGICAL_WIDTH / rect.width
  const scaleY = logicalHeight.value / rect.height
  return {
    x: (event.clientX - rect.left) * scaleX,
    y: (event.clientY - rect.top) * scaleY,
  }
}

function drawActionOnContext(ctx, action) {
  if (action.type === 'stroke') {
    const pts = action.points
    if (!pts?.length) return

    ctx.save()
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    ctx.lineWidth = action.size

    if (action.tool === 'eraser') {
      ctx.globalCompositeOperation = 'destination-out'
      ctx.strokeStyle = 'rgba(0, 0, 0, 1)'
      ctx.fillStyle = 'rgba(0, 0, 0, 1)'
    } else {
      ctx.globalCompositeOperation = 'source-over'
      ctx.strokeStyle = action.color
      ctx.fillStyle = action.color
    }

    if (pts.length === 1) {
      ctx.beginPath()
      ctx.arc(pts[0].x, pts[0].y, action.size / 2, 0, Math.PI * 2)
      ctx.fill()
    } else {
      ctx.beginPath()
      ctx.moveTo(pts[0].x, pts[0].y)
      for (let i = 1; i < pts.length - 1; i++) {
        const midX = (pts[i].x + pts[i + 1].x) / 2
        const midY = (pts[i].y + pts[i + 1].y) / 2
        ctx.quadraticCurveTo(pts[i].x, pts[i].y, midX, midY)
      }
      const last = pts[pts.length - 1]
      ctx.lineTo(last.x, last.y)
      ctx.stroke()
    }
    ctx.restore()
    return
  }

  if (action.type === 'text') {
    ctx.save()
    ctx.globalCompositeOperation = 'source-over'
    ctx.fillStyle = action.color
    ctx.textBaseline = 'middle'

    let fontSize = action.fontSize || 26
    const fontFamily = "'Pretendard', 'Noto Sans KR', 'Cambria Math', sans-serif"
    ctx.font = `600 ${fontSize}px ${fontFamily}`
    const maxW = LOGICAL_WIDTH - 64
    while (fontSize > 16 && ctx.measureText(action.text).width > maxW) {
      fontSize -= 2
      ctx.font = `600 ${fontSize}px ${fontFamily}`
    }
    ctx.fillText(action.text, action.x, action.y)
    ctx.restore()
  }
}

function redrawCanvas() {
  const canvas = canvasRef.value
  if (!canvas) return
  canvas.width = Math.round(LOGICAL_WIDTH * RENDER_SCALE)
  canvas.height = Math.round(logicalHeight.value * RENDER_SCALE)

  const ctx = canvas.getContext('2d')
  ctx.setTransform(RENDER_SCALE, 0, 0, RENDER_SCALE, 0, 0)
  ctx.clearRect(0, 0, LOGICAL_WIDTH, logicalHeight.value)

  for (const act of actions.value) {
    drawActionOnContext(ctx, act)
  }
}

function onPointerDown(event) {
  if (props.disabled) return
  if (event.button !== 0 && event.pointerType === 'mouse') return

  const canvas = canvasRef.value
  if (!canvas) return
  canvas.setPointerCapture?.(event.pointerId)

  const pt = getLogicalPoint(event)
  isDrawing.value = true
  activePointerId = event.pointerId

  activeStroke = {
    type: 'stroke',
    tool: tool.value,
    color: penColor.value,
    size: tool.value === 'eraser' ? 24 : penSize.value,
    points: [pt],
  }

  // 단일 탭(소수점 · 곱셈 기호 등) 즉시 렌더링
  const ctx = canvas.getContext('2d')
  ctx.setTransform(RENDER_SCALE, 0, 0, RENDER_SCALE, 0, 0)
  drawActionOnContext(ctx, activeStroke)
}

function onPointerMove(event) {
  if (!isDrawing.value || !activeStroke || event.pointerId !== activePointerId) return
  const canvas = canvasRef.value
  if (!canvas) return

  const pt = getLogicalPoint(event)
  const prev = activeStroke.points[activeStroke.points.length - 1]
  if (Math.hypot(pt.x - prev.x, pt.y - prev.y) < 1.2) return

  activeStroke.points.push(pt)

  const ctx = canvas.getContext('2d')
  ctx.setTransform(RENDER_SCALE, 0, 0, RENDER_SCALE, 0, 0)
  ctx.save()
  ctx.lineCap = 'round'
  ctx.lineJoin = 'round'
  ctx.lineWidth = activeStroke.size
  if (activeStroke.tool === 'eraser') {
    ctx.globalCompositeOperation = 'destination-out'
    ctx.strokeStyle = 'rgba(0, 0, 0, 1)'
  } else {
    ctx.globalCompositeOperation = 'source-over'
    ctx.strokeStyle = activeStroke.color
  }
  ctx.beginPath()
  ctx.moveTo(prev.x, prev.y)
  ctx.lineTo(pt.x, pt.y)
  ctx.stroke()
  ctx.restore()
}

function finishStroke(event) {
  if (!isDrawing.value || !activeStroke) return
  if (event && activePointerId !== null && event.pointerId !== activePointerId) return

  const canvas = canvasRef.value
  if (canvas && activePointerId !== null) {
    try {
      canvas.releasePointerCapture?.(activePointerId)
    } catch {
      // ignore
    }
  }

  actions.value.push(activeStroke)
  redoStack.value = []
  activeStroke = null
  activePointerId = null
  isDrawing.value = false
  notifyChange()
}

function handleUndo() {
  if (!canUndo.value || props.disabled) return
  const last = actions.value.pop()
  redoStack.value.push(last)
  redrawCanvas()
  notifyChange()
}

function handleRedo() {
  if (!canRedo.value || props.disabled) return
  const next = redoStack.value.pop()
  actions.value.push(next)
  redrawCanvas()
  notifyChange()
}

function clearCanvas() {
  actions.value = []
  redoStack.value = []
  logicalHeight.value = INITIAL_HEIGHT
  mathLineInput.value = ''
  nextTick(() => {
    redrawCanvas()
    notifyChange()
  })
}

function expandHeight() {
  if (!canExpand.value || props.disabled) return
  logicalHeight.value = Math.min(MAX_HEIGHT, logicalHeight.value + HEIGHT_STEP)
  nextTick(redrawCanvas)
}

function insertSymbol(sym) {
  const input = mathInputRef.value
  const current = mathLineInput.value
  if (!input) {
    mathLineInput.value = current + sym
    return
  }

  const start = input.selectionStart ?? current.length
  const end = input.selectionEnd ?? current.length
  mathLineInput.value = current.slice(0, start) + sym + current.slice(end)
  nextTick(() => {
    input.focus()
    const nextPos = start + sym.length
    input.setSelectionRange(nextPos, nextPos)
  })
}

function getNextTextLineY() {
  const textActions = actions.value.filter((a) => a.type === 'text')
  if (textActions.length === 0) return 48
  const lastY = Math.max(...textActions.map((a) => a.y))
  return lastY + 46
}

function addMathLine() {
  if (props.disabled) return
  const text = mathLineInput.value.trim()
  if (!text) return

  const nextY = getNextTextLineY()
  if (nextY > logicalHeight.value - 36 && logicalHeight.value < MAX_HEIGHT) {
    logicalHeight.value = Math.min(MAX_HEIGHT, logicalHeight.value + HEIGHT_STEP)
  }

  actions.value.push({
    type: 'text',
    text,
    x: 32,
    y: Math.min(nextY, logicalHeight.value - 26),
    color: penColor.value,
    fontSize: 26,
  })
  redoStack.value = []
  mathLineInput.value = ''

  nextTick(() => {
    redrawCanvas()
    notifyChange()
    mathInputRef.value?.focus()
  })
}

/**
 * Vision OCR 인식률을 극대화하기 위해 모눈/줄 배경 없이
 * 순백(#FFFFFF) 배경 위에 필기 레이어만 합성해 PNG File 생성
 */
async function exportImageFile(filename = 'web-handwriting.png') {
  if (!hasContent.value || !canvasRef.value) return null

  const exportCanvas = document.createElement('canvas')
  exportCanvas.width = canvasRef.value.width
  exportCanvas.height = canvasRef.value.height

  const ctx = exportCanvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, exportCanvas.width, exportCanvas.height)
  ctx.drawImage(canvasRef.value, 0, 0)

  const blob = await new Promise((resolve) => exportCanvas.toBlob(resolve, 'image/png'))
  if (!blob) return null
  return new File([blob], filename, { type: 'image/png' })
}

async function downloadSnapshot() {
  const file = await exportImageFile(`resolve-note-${Date.now()}.png`)
  if (!file) return
  const url = URL.createObjectURL(file)
  const a = document.createElement('a')
  a.href = url
  a.download = file.name
  a.click()
  URL.revokeObjectURL(url)
}

function onKeydown(event) {
  if (props.disabled) return
  const tag = event.target?.tagName?.toLowerCase()
  if (tag === 'input' || tag === 'textarea') return

  const isMod = event.ctrlKey || event.metaKey
  if (!isMod) return

  if (event.key.toLowerCase() === 'z' && !event.shiftKey) {
    event.preventDefault()
    handleUndo()
  } else if (
    event.key.toLowerCase() === 'y' ||
    (event.key.toLowerCase() === 'z' && event.shiftKey)
  ) {
    event.preventDefault()
    handleRedo()
  }
}

onMounted(() => {
  redrawCanvas()
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
})

defineExpose({
  exportImageFile,
  clearCanvas,
  hasContent,
})
</script>

<template>
  <div class="handwriting-pad" :class="{ 'is-disabled': disabled }">
    <!-- 1. 상단 필기 툴바 -->
    <div class="pad-toolbar">
      <div class="tool-group">
        <button type="button" class="tbtn" :class="{ active: tool === 'pen' }" :disabled="disabled"
          @click="tool = 'pen'">
          ✏️ 펜
        </button>
        <button type="button" class="tbtn" :class="{ active: tool === 'eraser' }" :disabled="disabled"
          @click="tool = 'eraser'">
          🧹 지우개
        </button>
      </div>

      <div class="tool-group" aria-label="펜 색상">
        <button v-for="c in PEN_COLORS" :key="c.value" type="button" class="color-dot"
          :class="{ active: tool === 'pen' && penColor === c.value }" :style="{ backgroundColor: c.value }"
          :title="c.label" :aria-label="`${c.label} 펜`" :disabled="disabled" @click="
            () => {
              penColor = c.value
              tool = 'pen'
            }
          " />
      </div>

      <div class="tool-group" aria-label="펜 굵기">
        <button v-for="s in PEN_SIZES" :key="s.value" type="button" class="tbtn tbtn-sm"
          :class="{ active: tool === 'pen' && penSize === s.value }" :disabled="disabled" @click="
            () => {
              penSize = s.value
              tool = 'pen'
            }
          ">
          {{ s.label }}
        </button>
      </div>

      <div class="tool-group" aria-label="노트 배경">
        <button v-for="bg in [
          { key: 'grid', label: '모눈' },
          { key: 'lined', label: '줄노트' },
          { key: 'blank', label: '무지' },
        ]" :key="bg.key" type="button" class="tbtn tbtn-sm" :class="{ active: paperStyle === bg.key }"
          :disabled="disabled" @click="paperStyle = bg.key">
          {{ bg.label }}
        </button>
      </div>

      <div class="tool-group tool-actions">
        <button type="button" class="tbtn tbtn-sm" title="실행 취소 (Ctrl+Z)" :disabled="disabled || !canUndo"
          @click="handleUndo">
          ↶ 취소
        </button>
        <button type="button" class="tbtn tbtn-sm" title="다시 실행 (Ctrl+Y)" :disabled="disabled || !canRedo"
          @click="handleRedo">
          ↷ 복구
        </button>
        <button type="button" class="tbtn tbtn-sm" :disabled="disabled || !canExpand" @click="expandHeight">
          + 공간 늘리기
        </button>
        <button type="button" class="tbtn tbtn-sm" :disabled="disabled || !hasContent" @click="downloadSnapshot">
          PNG 저장
        </button>
        <button type="button" class="tbtn tbtn-sm tbtn-danger" :disabled="disabled || !hasContent" @click="clearCanvas">
          전체 지우기
        </button>
      </div>
    </div>

    <!-- 2. 수식 키패드 & 줄 단위 수식 입력 바 (PC/모바일 겸용) -->
    <div class="math-bar">
      <div class="symbol-row" aria-label="자주 쓰는 수학 기호">
        <button v-for="sym in MATH_SYMBOLS" :key="sym" type="button" class="sym-btn" :disabled="disabled"
          @click="insertSymbol(sym)">
          {{ sym }}
        </button>
      </div>

      <div class="math-input-row">
        <input ref="mathInputRef" v-model="mathLineInput" type="text" class="input math-input" :disabled="disabled"
          placeholder="수식 텍스트로도 적을 수 있어요 (예: 2x + 3 = 11 ⇒ x = 4 · Enter로 노트에 추가)" @keyup.enter="addMathLine" />
        <button type="button" class="btn btn-secondary btn-sm add-line-btn"
          :disabled="disabled || !mathLineInput.trim()" @click="addMathLine">
          노트에 적기
        </button>
      </div>
    </div>

    <!-- 3. HTML5 Canvas 필기 영역 -->
    <div class="pad-stage" :class="[`paper-${paperStyle}`, { 'eraser-cursor': tool === 'eraser' }]">
      <canvas ref="canvasRef" class="pad-canvas" :style="{ aspectRatio: `${LOGICAL_WIDTH} / ${logicalHeight}` }"
        @pointerdown="onPointerDown" @pointermove="onPointerMove" @pointerup="finishStroke"
        @pointercancel="finishStroke" />

      <div v-if="!hasContent" class="pad-placeholder" aria-hidden="true">
        <strong>마우스 · 태블릿 펜 · 손가락으로 풀이 과정을 직접 써 보세요</strong>
        <span>또는 위 수식 입력창에 식을 적고 Enter를 누르면 노트에 깔끔하게 기록됩니다.</span>
      </div>
    </div>

    <p class="pad-tip">
      전송 시 격자·줄선은 자동으로 제거되고 <strong>흰 배경 위 풀이만 고해상도 PNG</strong>로 Vision AI에 전달됩니다.
    </p>
  </div>
</template>

<style scoped>
.handwriting-pad {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.handwriting-pad.is-disabled {
  opacity: 0.72;
  pointer-events: none;
}

.pad-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: var(--color-bg);
}

.tool-group {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding-right: 8px;
  border-right: 1px solid var(--color-border);
}

.tool-group:last-child {
  border-right: none;
  padding-right: 0;
}

.tool-actions {
  margin-left: auto;
  flex-wrap: wrap;
}

.tbtn {
  min-height: 32px;
  padding: 4px 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: var(--color-surface);
  color: var(--color-text-sub);
  font: inherit;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: border-color 0.14s ease, background-color 0.14s ease, color 0.14s ease;
}

.tbtn-sm {
  min-height: 30px;
  padding: 3px 9px;
  font-size: 12px;
}

.tbtn:hover:not(:disabled) {
  border-color: var(--color-primary-border);
  color: var(--color-text);
}

.tbtn.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.tbtn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.tbtn-danger:hover:not(:disabled) {
  border-color: #fca5a5;
  background: #fef2f2;
  color: #dc2626;
}

.color-dot {
  width: 24px;
  height: 24px;
  padding: 0;
  border-radius: 50%;
  border: 2px solid #ffffff;
  box-shadow: 0 0 0 1px var(--color-border-strong, #cbd5e1);
  cursor: pointer;
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}

.color-dot:hover {
  transform: scale(1.1);
}

.color-dot.active {
  box-shadow: 0 0 0 2.5px var(--color-primary);
  transform: scale(1.1);
}

/* ───── 수식 입력 바 ───── */
.math-bar {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fafcff;
}

.symbol-row {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.sym-btn {
  min-width: 30px;
  height: 28px;
  padding: 0 7px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.sym-btn:hover:not(:disabled) {
  border-color: var(--color-ai, #6d28d9);
  background: var(--color-ai-soft, #f3e8ff);
  color: var(--color-ai, #6d28d9);
}

.math-input-row {
  display: flex;
  gap: 8px;
}

.math-input {
  flex: 1;
  min-width: 0;
  min-height: 36px;
  font-size: 13.5px;
}

.add-line-btn {
  min-height: 36px;
  padding: 0 13px;
  font-size: 13px;
  white-space: nowrap;
}

/* ───── 캔버스 스테이지 ───── */
/* ───── 캔버스 스테이지 ───── */
.pad-stage {
  position: relative;
  width: 100%;
  border: 1.5px solid var(--color-border-strong, #cbd5e1);
  border-radius: 14px;
  background-color: #ffffff;
  overflow: hidden;
  box-shadow: inset 0 1px 4px rgba(15, 23, 42, 0.05);
  cursor: crosshair;
}

.pad-stage.eraser-cursor {
  cursor: cell;
}

.pad-stage.paper-grid {
  background-color: #ffffff;
  background-image:
    linear-gradient(to right, rgba(100, 116, 139, 0.42) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(100, 116, 139, 0.42) 1px, transparent 1px),
    linear-gradient(to right, rgba(100, 116, 139, 0.26) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(100, 116, 139, 0.26) 1px, transparent 1px);
  background-size: 120px 120px, 120px 120px, 24px 24px, 24px 24px;
  background-position: -1px -1px;
}

.pad-stage.paper-lined {
  background-color: #ffffff;
  background-image: linear-gradient(
    to bottom,
    transparent 0,
    transparent 43px,
    rgba(59, 130, 246, 0.38) 43px,
    rgba(59, 130, 246, 0.38) 44px
  );
  background-size: 100% 44px;
}

.pad-stage.paper-blank {
  background-color: #ffffff;
  background-image: none;
}

.pad-canvas {
  display: block;
  width: 100%;
  height: auto;
  background: transparent;
  touch-action: none;
  user-select: none;
}

.pad-placeholder {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  gap: 5px;
  padding: 20px;
  text-align: center;
  pointer-events: none;
  color: var(--color-text-muted);
}

.pad-placeholder strong {
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.pad-placeholder span {
  font-size: 12.5px;
}

.pad-tip {
  margin: 0;
  font-size: 12px;
  color: var(--color-text-muted);
}

@media (max-width: 768px) {
  .tool-group {
    border-right: none;
    padding-right: 0;
  }

  .tool-actions {
    margin-left: 0;
    width: 100%;
  }
}

@media (max-width: 640px) {
  .math-input-row {
    flex-direction: column;
  }

  .add-line-btn {
    width: 100%;
  }
}
</style>
