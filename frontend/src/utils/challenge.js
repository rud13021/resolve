import { useToastStore } from '@/stores/toast'

/**
 * 학습 습관 챌린지 화면 공통 값과 문구 (docs/challenge_design.md §2, §8).
 * 서버 규칙(§4-3)과 같은 상한을 쓴다. 날짜는 모두 한국 시간(KST) 기준이다.
 */

/** 목표 유형 (백엔드 GoalType 과 같다) */
export const GOAL_TYPES = [
  {
    value: 'SOLVE_COUNT',
    label: '문제 풀기',
    icon: '📝',
    unit: '문제',
    max: 500,
    desc: '서로 다른 문제를 풀 때마다 1개씩 올라가요.',
  },
  {
    value: 'CORRECT_COUNT',
    label: '정답 맞히기',
    icon: '✅',
    unit: '문제',
    max: 500,
    desc: '서로 다른 문제를 맞힐 때마다 1개씩 올라가요.',
  },
  {
    value: 'STUDY_DAYS',
    label: '매일 출석',
    icon: '📅',
    unit: '일',
    max: null, // 기간 일수까지
    desc: '하루에 정한 수만큼 서로 다른 문제를 풀면 출석으로 인정돼요.',
  },
  {
    value: 'WRONG_RESOLVE',
    label: '오답 극복',
    icon: '🔁',
    unit: '개',
    max: 200,
    desc: '오답노트에서 쌍둥이 문제로 극복하면 1개씩 올라가요.',
  },
]

export const GOAL_TYPE_MAP = Object.fromEntries(GOAL_TYPES.map((t) => [t.value, t]))

export const goalTypeOf = (value) => GOAL_TYPE_MAP[value] ?? GOAL_TYPE_MAP.SOLVE_COUNT

/** 전체 영역 값 (서버에 '전체'로 저장) */
export const ALL_CATEGORY = '전체'

/** 대상 영역 (math_problems.category 실제 값 11종, 서버가 같은 목록으로 검증한다) */
export const CHALLENGE_CATEGORIES = [
  '수와 연산',
  '문자와 식',
  '문자와 식(대수)',
  '함수',
  '함수와 수열',
  '기하',
  '확률과 통계',
  '미적분',
  '고등심화(대수/미적분)',
  '대학수학(미적분/선형대수)',
  '대학수학(현대대수)',
]

export const categoryLabel = (category) =>
  !category || category === ALL_CATEGORY ? '전체 영역' : category

/** 목록 탭 (status 쿼리 값과 같다). 'mine' 은 joined=true */
export const CHALLENGE_TABS = [
  { value: 'ongoing', label: '진행 중' },
  { value: 'upcoming', label: '시작 전' },
  { value: 'ended', label: '끝난 챌린지' },
  { value: 'mine', label: '내 챌린지' },
]

export const PHASE_LABEL = { ongoing: '진행 중', upcoming: '시작 전', ended: '종료' }

/** 내 참여 상태 문구 (§2-4) */
export const DISPLAY_STATUS = {
  IN_PROGRESS: { label: '도전 중', tone: 'primary' },
  COMPLETED: { label: '완주', tone: 'success' },
  FAILED: { label: '목표 미달', tone: 'muted' },
  DROPPED: { label: '참여 취소', tone: 'muted' },
}

export function displayStatusMessage(displayStatus, phase) {
  if (displayStatus === 'COMPLETED') return '완주했어요! 🎉'
  if (displayStatus === 'FAILED') return '아쉽게 목표에 닿지 못했어요'
  if (displayStatus === 'DROPPED') return '참여를 취소했어요'
  if (phase === 'upcoming') return '시작을 기다리고 있어요'
  return '도전 중이에요'
}

/** 개설 상한 (서버 §4-3 과 같다) */
export const CHALLENGE_LIMITS = {
  titleMin: 2,
  titleMax: 60,
  descriptionMax: 2000,
  imageUrlMax: 500,
  dailyMinMin: 1,
  dailyMinMax: 20,
  participantsMin: 2,
  participantsMax: 500,
  startWithinDays: 30,
  periodMaxDays: 90,
}

/** 오늘 날짜 (KST) 'yyyy-MM-dd' */
export function todayKst() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Seoul' }).format(new Date())
}

/** 'yyyy-MM-dd' + n일 → 'yyyy-MM-dd' (시간대와 상관없이 날짜만 계산) */
export function addDays(dateText, days) {
  const [y, m, d] = dateText.split('-').map(Number)
  const date = new Date(Date.UTC(y, m - 1, d + days))
  return date.toISOString().slice(0, 10)
}

/** 두 날짜 사이 일수 (끝 날짜 포함). 2026-12-01 ~ 2026-12-01 = 1 */
export function periodDays(startDate, endDate) {
  if (!startDate || !endDate) return 0
  const toUtc = (t) => {
    const [y, m, d] = t.split('-').map(Number)
    return Date.UTC(y, m - 1, d)
  }
  return Math.round((toUtc(endDate) - toUtc(startDate)) / 86400000) + 1
}

/** 2026-12-09 → 12.09 */
export const shortDate = (dateText) => (dateText ? dateText.slice(5).replace('-', '.') : '')

export const formatPeriod = (startDate, endDate) => `${shortDate(startDate)} ~ ${shortDate(endDate)}`

/** 카드 · 상세의 남은 기간 문구 */
export function dDayText({ status, daysLeft }) {
  if (status === 'ended') return '끝났어요'
  if (status === 'upcoming') return daysLeft <= 1 ? '내일 시작' : `${daysLeft}일 뒤 시작`
  return daysLeft <= 0 ? '오늘 마감' : `D-${daysLeft}`
}

/** 목표 수치 단위 */
export const targetText = (challenge) =>
  `${challenge.targetCount}${goalTypeOf(challenge.goalType).unit === '일' ? '일' : '개'}`

/** 카드 한 줄 목표 ("서로 다른 문제 100개") */
export function goalSummary(challenge) {
  const n = challenge.targetCount
  switch (challenge.goalType) {
    case 'CORRECT_COUNT':
      return `정답 ${n}개`
    case 'STUDY_DAYS':
      return `하루 ${challenge.dailyMin ?? 1}문제 · ${n}일 출석`
    case 'WRONG_RESOLVE':
      return `오답 ${n}개 극복`
    default:
      return `서로 다른 문제 ${n}개`
  }
}

/** 상세의 목표 설명 문장 */
export function goalSentence(challenge) {
  const area =
    !challenge.category || challenge.category === ALL_CATEGORY
      ? ''
      : `${challenge.category} 영역에서 `
  const n = challenge.targetCount
  switch (challenge.goalType) {
    case 'CORRECT_COUNT':
      return `${area}서로 다른 문제 ${n}개를 맞혀요. 같은 문제를 다시 맞혀도 한 번만 세요.`
    case 'STUDY_DAYS':
      return `${area}하루에 서로 다른 문제 ${challenge.dailyMin ?? 1}개 이상 풀면 출석으로 인정돼요. ${n}일 출석하면 완주예요.`
    case 'WRONG_RESOLVE':
      return `${area}오답노트에서 쌍둥이 문제로 극복하면 1개씩 올라가요. ${n}개를 극복하면 완주예요.`
    default:
      return `${area}서로 다른 문제 ${n}개를 풀어요. 같은 문제를 다시 풀어도 한 번만 세요.`
  }
}

/** 진행률 숫자 → "8%" (소수점은 필요할 때만) */
export const percentText = (rate) => `${Number(rate ?? 0).toFixed(rate % 1 === 0 ? 0 : 1)}%`

/** 여러 응답의 challengeUpdates 를 챌린지별로 합친다 (진단 5문항 등). 마지막 수치와 완주 여부를 남긴다. */
export function mergeChallengeUpdates(updates) {
  const byId = new Map()
  for (const u of updates ?? []) {
    const prev = byId.get(u.challengeId)
    byId.set(u.challengeId, {
      ...u,
      currentCount: Math.max(prev?.currentCount ?? 0, u.currentCount),
      newlyCompleted: Boolean(prev?.newlyCompleted || u.newlyCompleted),
    })
  }
  return [...byId.values()]
}

/**
 * 문제 제출 · 쌍둥이 극복 응답의 challengeUpdates 로 토스트 문구를 만든다 (§8-6).
 * 완주한 챌린지는 따로 강조하고, 나머지는 하나로 묶는다.
 * oneUnit: 이번 요청이 챌린지마다 1개씩 올린 경우(문제 1개 제출) "1개 반영" 으로 적는다.
 * @returns {{ message: string, type: 'info'|'celebrate' }[]}
 */
export function challengeUpdateToasts(updates, { oneUnit = true } = {}) {
  if (!Array.isArray(updates) || updates.length === 0) return []
  const completed = updates.filter((u) => u.newlyCompleted)
  const progressed = updates.filter((u) => !u.newlyCompleted)
  const toasts = completed.map((u) => ({
    message: `‘${u.title}’ 챌린지를 완주했어요!`,
    type: 'celebrate',
  }))
  if (progressed.length === 1) {
    const u = progressed[0]
    toasts.push({
      message: `‘${u.title}’에 ${oneUnit ? '1개 ' : ''}반영됐어요 (${u.currentCount}/${u.targetCount})`,
      type: 'info',
    })
  } else if (progressed.length > 1) {
    toasts.push({ message: `챌린지 ${progressed.length}개에 반영됐어요`, type: 'info' })
  }
  return toasts
}

/** challengeUpdates 를 공통 토스트로 띄운다. 비어 있으면 아무것도 하지 않는다. */
export function notifyChallengeUpdates(updates, options) {
  const toasts = challengeUpdateToasts(mergeChallengeUpdates(updates), options)
  if (toasts.length === 0) return
  const toast = useToastStore()
  toasts.forEach(({ message, type }) =>
    toast.show(message, { type, duration: type === 'celebrate' ? 6000 : 3500 }),
  )
}
