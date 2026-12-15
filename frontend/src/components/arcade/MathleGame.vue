<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

const emit = defineEmits(['record'])

const EQ_LEN = 8
const MAX_TRIES = 6

const KEY_ROWS = [
  ['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'],
  ['+', '-', '*', '/', '=', 'BACK', 'ENTER'],
]

const mode = ref('daily') // 'daily' | 'practice'
const target = ref('')
const guesses = ref([]) // [{ chars: string[], states: ('correct'|'present'|'absent')[] }]
const currentInput = ref('')
const status = ref('playing') // 'playing' | 'won' | 'lost'
const feedbackMsg = ref('')
const shakeRow = ref(false)

function displayChar(ch) {
  if (ch === '*') return '×'
  if (ch === '/') return '÷'
  return ch
}

// 날짜 기반 결정론적 난수 (오늘의 퍼즐용)
function createRng(seed) {
  let s = seed >>> 0
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0
    return s / 4294967296
  }
}

function getTodaySeed() {
  const now = new Date()
  const ymd = now.getFullYear() * 10000 + (now.getMonth() + 1) * 100 + now.getDate()
  return ymd * 2654435761
}

function randInt(rng, min, max) {
  return Math.floor(rng() * (max - min + 1)) + min
}

function generateEquation(rng) {
  for (let attempt = 0; attempt < 400; attempt++) {
    const pattern = randInt(rng, 0, 6)
    let eq = ''

    if (pattern === 0) {
      // AA+BB=CC
      const a = randInt(rng, 11, 79)
      const b = randInt(rng, 11, 99 - a)
      eq = `${a}+${b}=${a + b}`
    } else if (pattern === 1) {
      // AA-BB=CC
      const a = randInt(rng, 25, 98)
      const b = randInt(rng, 11, a - 10)
      eq = `${a}-${b}=${a - b}`
    } else if (pattern === 2) {
      // A*B+C=DD
      const a = randInt(rng, 2, 9)
      const b = randInt(rng, 2, 9)
      const c = randInt(rng, 1, 9)
      const res = a * b + c
      if (res >= 10 && res <= 99) eq = `${a}*${b}+${c}=${res}`
    } else if (pattern === 3) {
      // A*B-C=DD
      const a = randInt(rng, 3, 9)
      const b = randInt(rng, 4, 9)
      const c = randInt(rng, 1, 9)
      const res = a * b - c
      if (res >= 10 && res <= 99) eq = `${a}*${b}-${c}=${res}`
    } else if (pattern === 4) {
      // AA/B+C=D 또는 AA/B-C=D
      const b = randInt(rng, 2, 9)
      const q = randInt(rng, 2, 9)
      const a = b * q
      if (a >= 10 && a <= 99) {
        const c = randInt(rng, 1, 9)
        if (rng() < 0.5 && q + c <= 9) {
          eq = `${a}/${b}+${c}=${q + c}`
        } else if (q - c >= 1 && q - c <= 9) {
          eq = `${a}/${b}-${c}=${q - c}`
        }
      }
    } else if (pattern === 5) {
      // AA*B=CCC
      const a = randInt(rng, 13, 98)
      const b = randInt(rng, 2, 9)
      const res = a * b
      if (res >= 100 && res <= 999) eq = `${a}*${b}=${res}`
    } else {
      // AAA/B=CC
      const b = randInt(rng, 3, 9)
      const q = randInt(rng, 12, 99)
      const a = b * q
      if (a >= 100 && a <= 999) eq = `${a}/${b}=${q}`
    }

    if (eq.length === EQ_LEN) return eq
  }
  return '12+35=47'
}

// 안전한 사칙연산 파서 (우선순위 * / -> + -, eval 미사용)
function evalExpression(expr) {
  if (!/^\d+([+\-*/]\d+)*$/.test(expr)) return null
  const tokens = expr.match(/\d+|[+\-*/]/g)
  if (!tokens) return null

  // 선행 0 (예: 05) 불허
  for (let i = 0; i < tokens.length; i += 2) {
    if (tokens[i].length > 1 && tokens[i].startsWith('0')) return null
  }

  // 1단계: * / 계산
  const stack = [Number(tokens[0])]
  for (let i = 1; i < tokens.length; i += 2) {
    const op = tokens[i]
    const num = Number(tokens[i + 1])
    if (op === '*') {
      stack[stack.length - 1] *= num
    } else if (op === '/') {
      if (num === 0) return null
      stack[stack.length - 1] /= num
    } else {
      stack.push(op, num)
    }
  }

  // 2단계: + - 계산
  let acc = stack[0]
  for (let i = 1; i < stack.length; i += 2) {
    const op = stack[i]
    const num = stack[i + 1]
    acc = op === '+' ? acc + num : acc - num
  }
  return acc
}

function validateEquation(str) {
  if (str.length !== EQ_LEN) return '8칸을 모두 채워 주세요.'
  const parts = str.split('=')
  if (parts.length !== 2 || !parts[0] || !parts[1]) {
    return '등호(=)는 정확히 한 번 포함되어야 해요.'
  }
  const left = evalExpression(parts[0])
  const right = evalExpression(parts[1])
  if (left === null || right === null) {
    return '올바른 수식 형식이 아니에요. (연산자 중복 · 0으로 나누기 불가)'
  }
  if (Math.abs(left - right) > 1e-9) {
    return '좌변과 우변의 계산 결과가 같지 않아요!'
  }
  return ''
}

// 중복 문자를 정확히 처리하는 Wordle 2-Pass 평가
function evaluateGuess(guess, answer) {
  const states = Array(EQ_LEN).fill('absent')
  const remaining = {}

  for (let i = 0; i < EQ_LEN; i++) {
    if (guess[i] === answer[i]) {
      states[i] = 'correct'
    } else {
      remaining[answer[i]] = (remaining[answer[i]] || 0) + 1
    }
  }

  for (let i = 0; i < EQ_LEN; i++) {
    if (states[i] === 'correct') continue
    const ch = guess[i]
    if (remaining[ch] > 0) {
      states[i] = 'present'
      remaining[ch] -= 1
    }
  }

  return states
}

const keyStatuses = computed(() => {
  const rank = { absent: 1, present: 2, correct: 3 }
  const map = {}
  for (const row of guesses.value) {
    row.chars.forEach((ch, idx) => {
      const st = row.states[idx]
      if (!map[ch] || rank[st] > rank[map[ch]]) {
        map[ch] = st
      }
    })
  }
  return map
})

const boardRows = computed(() => {
  const rows = []
  for (let r = 0; r < MAX_TRIES; r++) {
    if (r < guesses.value.length) {
      rows.push({
        type: 'submitted',
        cells: guesses.value[r].chars.map((ch, idx) => ({
          ch,
          state: guesses.value[r].states[idx],
        })),
      })
    } else if (r === guesses.value.length && status.value === 'playing') {
      const cells = Array.from({ length: EQ_LEN }, (_, idx) => ({
        ch: currentInput.value[idx] || '',
        state: currentInput.value[idx] ? 'filled' : 'empty',
      }))
      rows.push({ type: 'current', cells })
    } else {
      rows.push({
        type: 'empty',
        cells: Array.from({ length: EQ_LEN }, () => ({ ch: '', state: 'empty' })),
      })
    }
  }
  return rows
})

function triggerShake(msg) {
  feedbackMsg.value = msg
  shakeRow.value = false
  window.requestAnimationFrame(() => {
    shakeRow.value = true
    window.setTimeout(() => {
      shakeRow.value = false
    }, 380)
  })
}

function pressKey(key) {
  if (status.value !== 'playing') return
  feedbackMsg.value = ''

  if (key === 'BACK') {
    currentInput.value = currentInput.value.slice(0, -1)
    return
  }

  if (key === 'ENTER') {
    const err = validateEquation(currentInput.value)
    if (err) {
      triggerShake(err)
      return
    }
    const chars = currentInput.value.split('')
    const states = evaluateGuess(currentInput.value, target.value)
    guesses.value = [...guesses.value, { chars, states }]
    const tries = guesses.value.length
    const solved = currentInput.value === target.value
    currentInput.value = ''

    if (solved) {
      status.value = 'won'
      feedbackMsg.value = `🎉 ${tries}번 만에 숨겨진 등식을 정확히 추리했어요!`
      emit('record', { game: 'mathle', won: true, tries })
    } else if (tries >= MAX_TRIES) {
      status.value = 'lost'
      feedbackMsg.value = `아쉬워요! 정답 등식은 ${target.value.split('').map(displayChar).join('')} 였어요.`
      emit('record', { game: 'mathle', won: false, tries })
    }
    return
  }

  if (currentInput.value.length < EQ_LEN) {
    currentInput.value += key
  }
}

function handleKeydown(e) {
  if (e.ctrlKey || e.metaKey || e.altKey) return
  if (e.key === 'Backspace') {
    e.preventDefault()
    pressKey('BACK')
  } else if (e.key === 'Enter') {
    e.preventDefault()
    pressKey('ENTER')
  } else if (/^[0-9+\-*/=]$/.test(e.key)) {
    e.preventDefault()
    pressKey(e.key)
  } else if (e.key === 'x' || e.key === 'X') {
    e.preventDefault()
    pressKey('*')
  }
}

function startNewGame(nextMode = mode.value) {
  mode.value = nextMode
  const rng = nextMode === 'daily' ? createRng(getTodaySeed()) : Math.random
  target.value = generateEquation(rng)
  guesses.value = []
  currentInput.value = ''
  status.value = 'playing'
  feedbackMsg.value = ''
}

onMounted(() => {
  startNewGame('daily')
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <div class="mathle-wrap">
    <div class="game-top">
      <div>
        <h2 class="game-title">수식 워들 (Mathle)</h2>
        <p class="game-desc">
          6번의 기회 안에 8칸짜리 올바른 수학 등식을 추리하세요. 키보드 입력도 지원합니다.
        </p>
      </div>
      <div class="mode-switch">
        <button type="button" class="mode-btn" :class="{ active: mode === 'daily' }" @click="startNewGame('daily')">
          오늘의 퍼즐
        </button>
        <button type="button" class="mode-btn" :class="{ active: mode === 'practice' }"
          @click="startNewGame('practice')">
          무한 연습
        </button>
      </div>
    </div>

    <!-- 범례 -->
    <div class="legend-bar">
      <span><i class="swatch sw-ok"></i> 위치·기호 일치</span>
      <span><i class="swatch sw-mid"></i> 등식에 포함 (위치 다름)</span>
      <span><i class="swatch sw-no"></i> 미포함</span>
    </div>

    <!-- 6x8 추리 보드 -->
    <div class="board" role="grid" aria-label="수식 워들 보드">
      <div v-for="(row, rIdx) in boardRows" :key="rIdx" class="board-row"
        :class="{ 'is-shaking': row.type === 'current' && shakeRow }">
        <div v-for="(cell, cIdx) in row.cells" :key="cIdx" class="tile" :class="`tile-${cell.state}`">
          {{ displayChar(cell.ch) }}
        </div>
      </div>
    </div>

    <!-- 상태 메시지 -->
    <p v-if="feedbackMsg" class="feedback-banner" :class="{
      'fb-win': status === 'won',
      'fb-lose': status === 'lost',
      'fb-warn': status === 'playing',
    }" role="status">
      {{ feedbackMsg }}
    </p>

    <div v-if="status !== 'playing'" class="result-actions">
      <button type="button" class="btn btn-primary" @click="startNewGame('practice')">
        새 퍼즐 도전하기 →
      </button>
    </div>

    <!-- 가상 수식 키패드 -->
    <div class="keypad" aria-label="수식 키패드">
      <div v-for="(row, idx) in KEY_ROWS" :key="idx" class="key-row">
        <button v-for="k in row" :key="k" type="button" class="key-btn" :class="[
          k === 'ENTER' ? 'key-enter' : '',
          k === 'BACK' ? 'key-back' : '',
          keyStatuses[k] ? `key-${keyStatuses[k]}` : '',
        ]" :disabled="status !== 'playing'" @click="pressKey(k)">
          {{ k === 'BACK' ? '⌫' : k === 'ENTER' ? '입력' : displayChar(k) }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.mathle-wrap {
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

.mode-switch {
  display: inline-flex;
  padding: 4px;
  border-radius: 10px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
  gap: 4px;
}

.mode-btn {
  padding: 6px 12px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.mode-btn.active {
  background: var(--color-primary);
  color: #ffffff;
}

.legend-bar {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--color-text-sub);
}

.swatch {
  display: inline-block;
  width: 11px;
  height: 11px;
  border-radius: 3px;
  margin-right: 5px;
  vertical-align: -1px;
}

.sw-ok {
  background: #10b981;
}

.sw-mid {
  background: #f59e0b;
}

.sw-no {
  background: #64748b;
}

.board {
  display: flex;
  flex-direction: column;
  gap: 7px;
  max-width: 460px;
  width: 100%;
  margin: 4px auto;
}

.board-row {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 6px;
}

@keyframes shake {

  0%,
  100% {
    transform: translateX(0);
  }

  25% {
    transform: translateX(-6px);
  }

  50% {
    transform: translateX(6px);
  }

  75% {
    transform: translateX(-4px);
  }
}

.board-row.is-shaking {
  animation: shake 0.36s ease;
}

.tile {
  aspect-ratio: 1 / 1;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  border: 1.5px solid var(--color-border);
  background: #ffffff;
  font-size: 20px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
  user-select: none;
  transition: transform 0.12s ease, background-color 0.2s ease, border-color 0.2s ease;
}

.tile-filled {
  border-color: var(--color-primary);
  background: #f5f8ff;
  color: var(--color-text);
  transform: scale(1.03);
}

.tile-correct {
  border-color: #059669;
  background: #10b981;
  color: #ffffff;
}

.tile-present {
  border-color: #d97706;
  background: #f59e0b;
  color: #ffffff;
}

.tile-absent {
  border-color: #475569;
  background: #64748b;
  color: #ffffff;
}

.feedback-banner {
  margin: 0 auto;
  max-width: 460px;
  width: 100%;
  padding: 11px 14px;
  border-radius: 12px;
  font-size: 13.5px;
  font-weight: 700;
  text-align: center;
}

.fb-win {
  background: var(--color-success-bg);
  color: var(--color-success);
  border: 1px solid #a7f3d0;
}

.fb-lose {
  background: var(--color-danger-bg);
  color: var(--color-danger);
  border: 1px solid #fecaca;
}

.fb-warn {
  background: var(--color-warn-bg);
  color: var(--color-warn);
  border: 1px solid #fde68a;
}

.result-actions {
  display: flex;
  justify-content: center;
}

.keypad {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-width: 520px;
  width: 100%;
  margin: 4px auto 0;
}

.key-row {
  display: flex;
  justify-content: center;
  gap: 6px;
}

.key-btn {
  flex: 1 1 0;
  min-width: 0;
  height: 46px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 16px;
  font-weight: 800;
  cursor: pointer;
  transition: background-color 0.14s ease, transform 0.08s ease;
}

.key-btn:hover:not(:disabled) {
  background: var(--color-surface-subtle);
}

.key-btn:active:not(:disabled) {
  transform: scale(0.96);
}

.key-enter {
  flex: 1.7 1 0;
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: #ffffff;
  font-size: 14px;
}

.key-enter:hover:not(:disabled) {
  background: var(--color-primary-hover);
}

.key-back {
  flex: 1.3 1 0;
}

.key-correct {
  background: #10b981;
  border-color: #059669;
  color: #ffffff;
}

.key-present {
  background: #f59e0b;
  border-color: #d97706;
  color: #ffffff;
}

.key-absent {
  background: #94a3b8;
  border-color: #64748b;
  color: #ffffff;
  opacity: 0.72;
}

@media (max-width: 520px) {
  .board-row {
    gap: 4px;
  }

  .tile {
    font-size: 16px;
    border-radius: 8px;
  }

  .key-btn {
    height: 42px;
    font-size: 14.5px;
  }
}
</style>
