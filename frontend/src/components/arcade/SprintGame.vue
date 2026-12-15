<script setup>
import { onBeforeUnmount, ref } from 'vue'

const emit = defineEmits(['record'])

const TOPICS = [
  { key: 'ALL', label: '전체 랜덤' },
  { key: 'ALGEBRA', label: '대수·방정식' },
  { key: 'FUNC', label: '함수·수열' },
  { key: 'GEO_STAT', label: '기하·확률' },
  { key: 'UNIV', label: '대학수학 OX' },
]

const UNIV_OX_POOL = [
  { q: '정사각행렬 A의 행렬식 det(A) ≠ 0 이면 A는 역행렬을 가진다.', ans: 'O' },
  { q: '모든 순환군(Cyclic Group)은 아벨군(가환군)이다.', ans: 'O' },
  { q: '닫힌구간에서 연속인 함수는 그 구간에서 항상 미분가능하다.', ans: 'X' },
  { q: '대칭군 S₃ 의 위수(|S₃|)는 6이다.', ans: 'O' },
  { q: '라그랑주 정리에 의해 유한군 G의 부분군 H의 위수는 |G|의 약수이다.', ans: 'O' },
  { q: '모든 아벨군은 순환군이다.', ans: 'X' },
  { q: 'n×n 행렬 A의 고유값이 모두 0이면 A는 반드시 영행렬이다.', ans: 'X' },
  { q: '급수 ∑(1/n) (조화급수)는 수렴한다.', ans: 'X' },
  { q: '대칭행렬(Aᵀ = A)의 모든 고유값은 실수이다.', ans: 'O' },
  { q: '서로 다른 두 고유값에 대응하는 고유벡터는 항상 일차독립이다.', ans: 'O' },
]

const topic = ref('ALL')
const phase = ref('ready') // 'ready' | 'playing' | 'done'
const timeLeft = ref(60)
const score = ref(0)
const combo = ref(0)
const maxCombo = ref(0)
const solved = ref(0)
const correct = ref(0)
const currentQ = ref(null)
const flash = ref('') // 'ok' | 'wrong' | ''
let timerId = null

function rInt(min, max) {
  return Math.floor(Math.random() * (max - min + 1)) + min
}

function makeChoices(answer, deltas) {
  const set = new Set([answer])
  for (const d of deltas) {
    if (set.size >= 4) break
    set.add(answer + d)
  }
  while (set.size < 4) set.add(answer + rInt(-9, 9))
  return [...set].sort(() => Math.random() - 0.5).map(String)
}

function genAlgebra() {
  if (Math.random() < 0.5) {
    const x = rInt(-6, 9)
    const a = rInt(2, 7)
    const b = rInt(-12, 12)
    const c = a * x + b
    const sign = b >= 0 ? `+ ${b}` : `- ${Math.abs(b)}`
    return {
      tag: '대수·방정식',
      q: `일차방정식  ${a}x ${sign} = ${c}  의 해 x는?`,
      ans: String(x),
      options: makeChoices(x, [-2, -1, 1, 2, 3]),
    }
  }
  const r1 = rInt(-5, 6)
  const r2 = rInt(-5, 6)
  const sum = r1 + r2
  const prod = r1 * r2
  const askSum = Math.random() < 0.5
  const ans = askSum ? sum : prod
  const bStr = -sum === 0 ? '' : -sum > 0 ? `+ ${-sum}x` : `- ${Math.abs(-sum)}x`
  const cStr = prod === 0 ? '' : prod > 0 ? `+ ${prod}` : `- ${Math.abs(prod)}`
  return {
    tag: '대수·근과 계수',
    q: `이차방정식  x² ${bStr} ${cStr} = 0  의 두 근의 ${askSum ? '합' : '곱'}은?`,
    ans: String(ans),
    options: makeChoices(ans, [-sum || 2, -2, -1, 1, 2]),
  }
}

function genFunc() {
  if (Math.random() < 0.5) {
    const a1 = rInt(1, 9)
    const d = rInt(2, 6)
    const n = rInt(4, 9)
    const ans = a1 + (n - 1) * d
    return {
      tag: '등차수열',
      q: `첫째항이 ${a1}, 공차가 ${d}인 등차수열의 제${n}항은?`,
      ans: String(ans),
      options: makeChoices(ans, [-d, d, -2, 2]),
    }
  }
  const p = rInt(-5, 5)
  const q = rInt(-6, 6)
  const xStr = p === 0 ? 'x²' : p > 0 ? `(x - ${p})²` : `(x + ${Math.abs(p)})²`
  const qStr = q === 0 ? '' : q > 0 ? ` + ${q}` : ` - ${Math.abs(q)}`
  return {
    tag: '이차함수',
    q: `이차함수  y = 2${xStr}${qStr}  의 꼭짓점 x좌표는?`,
    ans: String(p),
    options: makeChoices(p, [-p || 2, -1, 1, 2]),
  }
}

function genGeoStat() {
  if (Math.random() < 0.5) {
    const n = rInt(4, 7)
    const r = 2
    const ans = (n * (n - 1)) / 2
    return {
      tag: '경우의 수·조합',
      q: `서로 다른 ${n}명 중 대표 ${r}명을 뽑는 경우의 수 (${n}C${r})는?`,
      ans: String(ans),
      options: makeChoices(ans, [-n, n, -2, 3]),
    }
  }
  const triples = [[3, 4, 5], [5, 12, 13], [6, 8, 10], [8, 15, 17], [9, 12, 15]]
  const [a, b, c] = triples[rInt(0, triples.length - 1)]
  return {
    tag: '피타고라스 정리',
    q: `직각삼각형에서 직각을 낀 두 변의 길이가 ${a}, ${b}일 때 빗변의 길이는?`,
    ans: String(c),
    options: makeChoices(c, [-2, -1, 1, 2]),
  }
}

function genUniv() {
  const item = UNIV_OX_POOL[rInt(0, UNIV_OX_POOL.length - 1)]
  return { tag: '대학수학 OX', q: item.q, ans: item.ans, options: ['O', 'X'] }
}

function nextQuestion() {
  let pool = topic.value
  if (pool === 'ALL') {
    const keys = ['ALGEBRA', 'FUNC', 'GEO_STAT', 'UNIV']
    pool = keys[rInt(0, keys.length - 1)]
  }
  if (pool === 'ALGEBRA') currentQ.value = genAlgebra()
  else if (pool === 'FUNC') currentQ.value = genFunc()
  else if (pool === 'GEO_STAT') currentQ.value = genGeoStat()
  else currentQ.value = genUniv()
}

function stopTimer() {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
}

function startSprint() {
  stopTimer()
  phase.value = 'playing'
  timeLeft.value = 60
  score.value = 0
  combo.value = 0
  maxCombo.value = 0
  solved.value = 0
  correct.value = 0
  flash.value = ''
  nextQuestion()

  timerId = window.setInterval(() => {
    timeLeft.value -= 1
    if (timeLeft.value <= 0) {
      stopTimer()
      phase.value = 'done'
      emit('record', { game: 'sprint', score: score.value, maxCombo: maxCombo.value })
    }
  }, 1000)
}

function choose(opt) {
  if (phase.value !== 'playing' || !currentQ.value) return
  solved.value += 1
  if (opt === currentQ.value.ans) {
    correct.value += 1
    combo.value += 1
    if (combo.value > maxCombo.value) maxCombo.value = combo.value
    score.value += 10 + Math.min(20, combo.value * 2)
    flash.value = 'ok'
  } else {
    combo.value = 0
    score.value = Math.max(0, score.value - 3)
    flash.value = 'wrong'
  }
  window.setTimeout(() => { flash.value = '' }, 220)
  nextQuestion()
}

onBeforeUnmount(stopTimer)
</script>

<template>
  <div class="sprint-wrap">
    <div class="game-top">
      <div>
        <h2 class="game-title">60초 수리 콤보 스프린트</h2>
        <p class="game-desc">
          원하는 수학 영역을 고르고 60초 안에 연속 정답 콤보를 쌓아보세요! (연속 정답 시 가산점)
        </p>
      </div>
      <div v-if="phase === 'playing'" class="hud-row">
        <div class="hud-pill" :class="{ 'hud-low': timeLeft <= 10 }">⏱ {{ timeLeft }}초</div>
        <div class="hud-pill hud-score">점수 {{ score }}</div>
        <div v-if="combo >= 2" class="hud-pill hud-combo">🔥 {{ combo }} 콤보</div>
      </div>
    </div>

    <!-- 시작 전 -->
    <div v-if="phase === 'ready'" class="ready-box">
      <div class="topic-chips">
        <button v-for="t in TOPICS" :key="t.key" type="button" class="topic-chip" :class="{ active: topic === t.key }"
          @click="topic = t.key">
          {{ t.label }}
        </button>
      </div>
      <button type="button" class="btn btn-primary btn-lg" @click="startSprint">
        ⚡ 60초 스프린트 시작하기
      </button>
    </div>

    <!-- 플레이 중 -->
    <div v-else-if="phase === 'playing' && currentQ" class="play-card"
      :class="{ 'fl-ok': flash === 'ok', 'fl-wrong': flash === 'wrong' }">
      <span class="q-tag">{{ currentQ.tag }}</span>
      <p class="q-text">{{ currentQ.q }}</p>
      <div class="opt-grid" :class="{ 'opt-ox': currentQ.options.length === 2 }">
        <button v-for="opt in currentQ.options" :key="opt" type="button" class="opt-btn" @click="choose(opt)">
          {{ opt }}
        </button>
      </div>
    </div>

    <!-- 종료 결과 -->
    <div v-else class="done-box">
      <span class="done-kicker">TIME UP!</span>
      <strong class="done-score">{{ score }}점</strong>
      <p class="done-meta">
        정답 {{ correct }} / {{ solved }}문항
        ({{ solved ? Math.round((correct / solved) * 100) : 0 }}%) · 최고 콤보 {{ maxCombo }}연속
      </p>
      <div class="done-actions">
        <button type="button" class="btn btn-primary" @click="startSprint">다시 도전하기</button>
        <button type="button" class="btn btn-secondary" @click="phase = 'ready'">영역 다시 고르기</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.sprint-wrap {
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

.hud-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.hud-pill {
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid var(--color-border);
  background: var(--color-bg);
  font-size: 13.5px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.hud-low {
  border-color: #fca5a5;
  background: #fef2f2;
  color: var(--color-danger);
}

.hud-score {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.hud-combo {
  border-color: #fde68a;
  background: #fffbeb;
  color: #b45309;
}

.ready-box,
.done-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 18px;
  padding: 34px 20px;
  border-radius: 16px;
  border: 1px solid var(--color-border);
  background: #fafcff;
  text-align: center;
}

.topic-chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}

.topic-chip {
  min-height: 38px;
  padding: 6px 15px;
  border-radius: 999px;
  border: 1.5px solid var(--color-border);
  background: #ffffff;
  color: var(--color-text-sub);
  font: inherit;
  font-size: 13.5px;
  font-weight: 700;
  cursor: pointer;
}

.topic-chip.active {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #ffffff;
}

.play-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 18px;
  padding: 28px 22px;
  border-radius: 16px;
  border: 2px solid var(--color-border);
  background: #ffffff;
  text-align: center;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.play-card.fl-ok {
  border-color: #10b981;
  background: #f0fdf7;
}

.play-card.fl-wrong {
  border-color: #ef4444;
  background: #fef2f2;
}

.q-tag {
  padding: 4px 11px;
  border-radius: 999px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 12px;
  font-weight: 800;
}

.q-text {
  margin: 0;
  font-size: 20px;
  font-weight: 800;
  line-height: 1.5;
  max-width: 560px;
}

.opt-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  width: 100%;
  max-width: 480px;
}

.opt-btn {
  min-height: 56px;
  border-radius: 12px;
  border: 1.5px solid var(--color-border);
  background: #fafcff;
  font: inherit;
  font-size: 18px;
  font-weight: 800;
  cursor: pointer;
  transition: border-color 0.14s ease, background-color 0.14s ease, transform 0.08s ease;
}

.opt-btn:hover {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.opt-btn:active {
  transform: scale(0.97);
}

.done-kicker {
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.08em;
  color: var(--color-ai, #6d28d9);
}

.done-score {
  font-size: 38px;
  font-weight: 900;
  color: var(--color-primary);
  line-height: 1;
}

.done-meta {
  margin: 0;
  font-size: 14.5px;
  color: var(--color-text-sub);
}

.done-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.btn-lg {
  min-height: 46px;
  padding: 0 24px;
  font-size: 15px;
}
</style>
