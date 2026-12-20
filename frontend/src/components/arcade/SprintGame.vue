<script setup>
import { onBeforeUnmount, ref } from 'vue'

const emit = defineEmits(['record'])

const TOPICS = [
  { key: 'ALL', label: '전체 랜덤' },
  { key: 'ALGEBRA', label: '대수·방정식' },
  { key: 'FUNC', label: '함수·수열' },
  { key: 'GEO_STAT', label: '기하·확률' },
  { key: 'UNIV', label: '대학수학 (OX + 계산)' },
]

const UNIV_OX_POOL = [
  // 선형대수
  { tag: '선형대수 OX', q: '정사각행렬 A의 행렬식 det(A) ≠ 0 이면 A는 역행렬을 가진다.', ans: 'O' },
  { tag: '선형대수 OX', q: 'n×n 행렬 A의 고유값이 모두 0이면 A는 반드시 영행렬이다.', ans: 'X' },
  { tag: '선형대수 OX', q: '실대칭행렬(Aᵀ = A)의 모든 고유값은 실수이다.', ans: 'O' },
  { tag: '선형대수 OX', q: '서로 다른 두 고유값에 대응하는 고유벡터는 항상 일차독립이다.', ans: 'O' },
  { tag: '선형대수 OX', q: '가역행렬 A에 대해 det(A⁻¹) = 1 / det(A) 이다.', ans: 'O' },
  { tag: '선형대수 OX', q: '두 n×n 행렬 A, B에 대해 det(AB) = det(A)det(B) 이다.', ans: 'O' },
  { tag: '선형대수 OX', q: '두 n×n 행렬 A, B에 대해 (AB)ᵀ = AᵀBᵀ 가 항상 성립한다.', ans: 'X' },
  { tag: '선형대수 OX', q: '행렬 A의 계수(rank)와 전치행렬 Aᵀ의 계수는 항상 같다.', ans: 'O' },
  { tag: '선형대수 OX', q: '선형변환 T: ℝ³ → ℝ² 는 단사(일대일) 함수가 될 수 있다.', ans: 'X' },
  { tag: '선형대수 OX', q: '실행렬 A의 대각합 tr(A)는 모든 고유값의 합(중복 포함)과 같다.', ans: 'O' },
  { tag: '선형대수 OX', q: '행렬 곱셈은 일반적으로 교환법칙(AB = BA)이 성립한다.', ans: 'X' },
  { tag: '선형대수 OX', q: '직교행렬 Q(QᵀQ = I)의 행렬식 det(Q)는 1 또는 -1이다.', ans: 'O' },
  { tag: '선형대수 OX', q: '벡터공간의 두 부분공간의 교집합은 항상 부분공간이다.', ans: 'O' },
  // 현대대수
  { tag: '현대대수 OX', q: '모든 순환군(Cyclic Group)은 아벨군(가환군)이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '모든 아벨군은 순환군이다.', ans: 'X' },
  { tag: '현대대수 OX', q: '대칭군 S₃ 의 위수(|S₃|)는 6이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '대칭군 S₃ 는 아벨군(가환군)이다.', ans: 'X' },
  { tag: '현대대수 OX', q: '라그랑주 정리에 의해 유한군 G의 부분군 H의 위수는 |G|의 약수이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '모든 체(Field)는 정역(Integral Domain)이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '모든 정역(Integral Domain)은 체(Field)이다.', ans: 'X' },
  { tag: '현대대수 OX', q: '유한 정역(Finite Integral Domain)은 항상 체(Field)이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '정수환 ℤₙ 이 체(Field)가 될 필요충분조건은 n이 소수인 것이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '아벨군의 모든 부분군은 정규부분군이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '위수가 소수 p인 군은 항상 순환군이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '위수가 4인 군은 모두 아벨군이다.', ans: 'O' },
  { tag: '현대대수 OX', q: '군 준동형사상 φ: G → H 의 핵(Ker φ)은 G의 정규부분군이다.', ans: 'O' },
  // 대학 미적분
  { tag: '대학미적분 OX', q: '닫힌구간에서 연속인 함수는 그 구간에서 항상 미분가능하다.', ans: 'X' },
  { tag: '대학미적분 OX', q: '어떤 점에서 미분가능한 함수는 그 점에서 항상 연속이다.', ans: 'O' },
  { tag: '대학미적분 OX', q: '조화급수 ∑(1/n) (n=1→∞)은 수렴한다.', ans: 'X' },
  { tag: '대학미적분 OX', q: '교대조화급수 ∑(-1)ⁿ⁺¹/n (n=1→∞)은 수렴한다.', ans: 'O' },
  { tag: '대학미적분 OX', q: '무한급수 ∑aₙ 이 수렴하면 lim(n→∞) aₙ = 0 이다.', ans: 'O' },
  { tag: '대학미적분 OX', q: 'lim(n→∞) aₙ = 0 이면 무한급수 ∑aₙ 은 항상 수렴한다.', ans: 'X' },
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
const inputLocked = ref(false)
const pickedOpt = ref(null)
const feedbackMsg = ref('')
let univOxDeck = []
let timerId = null
let nextTimerId = null

function rInt(min, max) {
  return Math.floor(Math.random() * (max - min + 1)) + min
}

function gcd(a, b) {
  let x = Math.abs(a)
  let y = Math.abs(b)
  while (y !== 0) {
    const t = x % y
    x = y
    y = t
  }
  return x
}

function lcm(a, b) {
  return Math.abs(a * b) / gcd(a, b)
}

function refillUnivDeck() {
  univOxDeck = [...UNIV_OX_POOL].sort(() => Math.random() - 0.5)
}

function makeChoices(answer, deltas) {
  const set = new Set([answer])
  for (const d of deltas) {
    if (set.size >= 4) break
    set.add(answer + d)
  }
  let guard = 0
  while (set.size < 4 && guard < 40) {
    guard += 1
    set.add(answer + rInt(-8, 8))
  }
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

function genUnivCalc() {
  const kind = rInt(0, 4)
  if (kind === 0) {
    const a = rInt(-4, 5)
    const b = rInt(-4, 5)
    const c = rInt(-4, 5)
    const d = rInt(-4, 5)
    const ans = a * d - b * c
    return {
      tag: '선형대수·행렬식',
      q: `2×2 행렬  A = [[${a}, ${b}], [${c}, ${d}]]  의 행렬식 det(A)는?`,
      ans: String(ans),
      options: makeChoices(ans, [2 * b * c || 4, -2, 2, 4]),
    }
  }
  if (kind === 1) {
    const a = rInt(-6, 7)
    const b = rInt(-5, 5)
    const c = rInt(-5, 5)
    const d = rInt(-6, 7)
    const ans = a + d
    return {
      tag: '선형대수·고유값',
      q: `2×2 행렬  A = [[${a}, ${b}], [${c}, ${d}]]  의 두 고유값의 합(tr A)은?`,
      ans: String(ans),
      options: makeChoices(ans, [b + c - ans || 3, -2, 2, 1]),
    }
  }
  if (kind === 2) {
    const u = [rInt(-3, 4), rInt(-3, 4), rInt(-3, 4)]
    const v = [rInt(-3, 4), rInt(-3, 4), rInt(-3, 4)]
    const ans = u[0] * v[0] + u[1] * v[1] + u[2] * v[2]
    return {
      tag: '선형대수·내적',
      q: `두 벡터 u = (${u.join(', ')}), v = (${v.join(', ')}) 의 내적 u · v 는?`,
      ans: String(ans),
      options: makeChoices(ans, [-3, -1, 2, 4]),
    }
  }
  if (kind === 3) {
    const ns = [8, 10, 12, 15, 16, 18, 20]
    const n = ns[rInt(0, ns.length - 1)]
    const k = rInt(1, n - 1)
    const ans = n / gcd(n, k)
    const divisors = [1, 2, 3, 4, 5, 6, 8, 9, 10, 12, 15, 16, 18, 20].filter((x) => n % x === 0 && x !== ans)
    const set = new Set([ans])
    for (const d of divisors.sort(() => Math.random() - 0.5)) {
      if (set.size >= 4) break
      set.add(d)
    }
    while (set.size < 4) set.add(ans + rInt(1, 5))
    return {
      tag: '현대대수·순환군',
      q: `덧셈군 ℤ_${n} 에서 원소 ${k} 의 위수(order)는?`,
      ans: String(ans),
      options: [...set].sort(() => Math.random() - 0.5).map(String),
    }
  }
  const pairs = [[2, 3], [2, 4], [3, 4], [2, 5], [3, 5], [4, 6], [3, 6], [4, 5]]
  const [l1, l2] = pairs[rInt(0, pairs.length - 1)]
  const ans = lcm(l1, l2)
  return {
    tag: '현대대수·대칭군',
    q: `대칭군에서 길이가 각각 ${l1}, ${l2}인 서로소 두 사이클의 곱의 위수는?`,
    ans: String(ans),
    options: makeChoices(ans, [l1 + l2 - ans || 2, l1 * l2 - ans || -2, 1, 3]),
  }
}

function genUniv() {
  if (Math.random() < 0.5) {
    if (univOxDeck.length === 0) refillUnivDeck()
    const item = univOxDeck.pop()
    return { tag: item.tag, q: item.q, ans: item.ans, options: ['O', 'X'] }
  }
  return genUnivCalc()
}

function nextQuestion() {
  pickedOpt.value = null
  feedbackMsg.value = ''
  flash.value = ''
  inputLocked.value = false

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

function clearTimers() {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
  if (nextTimerId !== null) {
    window.clearTimeout(nextTimerId)
    nextTimerId = null
  }
}

function startSprint() {
  clearTimers()
  refillUnivDeck()
  phase.value = 'playing'
  timeLeft.value = 60
  score.value = 0
  combo.value = 0
  maxCombo.value = 0
  solved.value = 0
  correct.value = 0
  nextQuestion()

  timerId = window.setInterval(() => {
    timeLeft.value -= 1
    if (timeLeft.value <= 0) {
      clearTimers()
      inputLocked.value = false
      phase.value = 'done'
      emit('record', { game: 'sprint', score: score.value, maxCombo: maxCombo.value })
    }
  }, 1000)
}

function choose(opt) {
  if (phase.value !== 'playing' || !currentQ.value || inputLocked.value) return
  inputLocked.value = true
  pickedOpt.value = opt
  solved.value += 1

  const isOx = currentQ.value.options.length === 2
  if (opt === currentQ.value.ans) {
    correct.value += 1
    combo.value += 1
    if (combo.value > maxCombo.value) maxCombo.value = combo.value
    const gained = 10 + Math.min(20, combo.value * 2)
    score.value += gained
    flash.value = 'ok'
    feedbackMsg.value = `정답! +${gained}점`
    nextTimerId = window.setTimeout(() => {
      if (phase.value === 'playing') nextQuestion()
    }, 150)
  } else {
    combo.value = 0
    const penalty = isOx ? 15 : 8
    score.value = Math.max(0, score.value - penalty)
    flash.value = 'wrong'
    feedbackMsg.value = `오답! 정답은 '${currentQ.value.ans}' (-${penalty}점 · 잠시 대기)`
    nextTimerId = window.setTimeout(() => {
      if (phase.value === 'playing') nextQuestion()
    }, 850)
  }
}

onBeforeUnmount(clearTimers)
</script>

<template>
  <div class="sprint-wrap">
    <div class="game-top">
      <div>
        <h2 class="game-title">60초 수리 콤보 스프린트</h2>
        <p class="game-desc">
          원하는 수학 영역을 고르고 60초 안에 연속 정답 콤보를 쌓아보세요!
          (오답 시 4지선다 -8점 · OX -15점 및 0.85초 대기)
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
      <p class="fb-line" :class="{ 'fb-ok': flash === 'ok', 'fb-wrong': flash === 'wrong' }">
        {{ feedbackMsg || '\u00A0' }}
      </p>
      <div class="opt-grid" :class="{ 'opt-ox': currentQ.options.length === 2 }">
        <button v-for="opt in currentQ.options" :key="opt" type="button" class="opt-btn" :class="{
          'opt-correct': inputLocked && opt === currentQ.ans,
          'opt-wrong': inputLocked && pickedOpt === opt && opt !== currentQ.ans,
        }" :disabled="inputLocked" @click="choose(opt)">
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
  gap: 12px;
  padding: 26px 22px;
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

.fb-line {
  margin: 0;
  min-height: 20px;
  font-size: 13px;
  font-weight: 800;
}

.fb-ok {
  color: var(--color-success);
}

.fb-wrong {
  color: var(--color-danger);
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

.opt-btn:hover:not(:disabled) {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
  color: var(--color-primary);
}

.opt-btn:active:not(:disabled) {
  transform: scale(0.97);
}

.opt-btn:disabled {
  cursor: default;
}

.opt-correct {
  border-color: #10b981 !important;
  background: #ecfdf5 !important;
  color: var(--color-success) !important;
}

.opt-wrong {
  border-color: #ef4444 !important;
  background: #fef2f2 !important;
  color: var(--color-danger) !important;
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
