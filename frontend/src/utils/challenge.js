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
  {
    value: 'STREAK_SOLVE',
    label: '연속 풀기',
    icon: '🔥',
    unit: '일',
    max: null, // 기간 일수까지
    desc: '하루도 빠지지 않고 정한 수만큼 문제를 푼 날이 이어지면 올라가요. 끊겨도 최고 기록은 남아요.',
  },
]

export const GOAL_TYPE_MAP = Object.fromEntries(GOAL_TYPES.map((t) => [t.value, t]))

export const goalTypeOf = (value) => GOAL_TYPE_MAP[value] ?? GOAL_TYPE_MAP.SOLVE_COUNT

/** 하루 기준(dailyMin)을 쓰고 목표 상한이 기간 일수인 날짜형 유형 (백엔드 GoalType.usesDailyMin) */
export const usesDailyMin = (goalType) => goalType === 'STUDY_DAYS' || goalType === 'STREAK_SOLVE'

/** 진행 값이 최장 연속 일수인 유형 (§14-4) */
export const isStreakType = (goalType) => goalType === 'STREAK_SOLVE'

/** 챌린지 등급 (§14-3, 서버 ChallengeTier 와 같다). 목표 대비 25 · 50 · 75 · 100%(= 완주) */
export const CHALLENGE_TIERS = [
  { key: 'BRONZE', label: '브론즈', icon: '🥉', percent: 25 },
  { key: 'SILVER', label: '실버', icon: '🥈', percent: 50 },
  { key: 'GOLD', label: '골드', icon: '🥇', percent: 75 },
  { key: 'MASTER', label: '마스터', icon: '👑', percent: 100 },
]

export const TIER_MAP = Object.fromEntries(CHALLENGE_TIERS.map((t) => [t.key, t]))

export const tierOf = (key) => (key ? (TIER_MAP[key] ?? null) : null)

/** 다음 등급과 남은 수. 마지막 단계까지 닿았으면 null */
export function nextTier(thresholds, currentCount) {
  const next = (thresholds ?? []).find((t) => currentCount < t.count)
  return next ? { ...tierOf(next.tier), count: next.count, remaining: next.count - currentCount } : null
}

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

/**
 * 상세 "바로 학습하러 가기" 대상 (설계 §15-2, T-FB1-1).
 * 문제형 · 날짜형 유형은 문제 은행(/problems)으로, 영역이 있으면 ?category= 로 걸러서 연다.
 * 오답 극복은 오답 클리닉(/wrong-notes)으로 보낸다 (오답 목록에는 영역 필터가 없다).
 * @returns {{ to: object, icon: string, label: string, hint: string }}
 */
export function studyLinkOf(challenge) {
  const area =
    challenge.category && challenge.category !== ALL_CATEGORY ? challenge.category : null
  if (challenge.goalType === 'WRONG_RESOLVE') {
    return {
      to: { name: 'wrong-notes' },
      icon: '🔁',
      label: '오답 클리닉 열기',
      hint: `${area ? `‘${area}’ 오답만 세요. ` : ''}쌍둥이 문제로 극복하면 1개씩 올라가요.`,
    }
  }
  const daily = challenge.dailyMin ?? 1
  const byType = {
    SOLVE_COUNT: ['📝', '문제 풀러 가기', '아직 안 푼 문제를 풀 때마다 1개씩 올라가요.'],
    CORRECT_COUNT: ['✅', '정답 맞히러 가기', '처음 맞힌 문제만 세요.'],
    STUDY_DAYS: ['📅', '오늘 출석하러 가기', `오늘 서로 다른 문제 ${daily}개를 풀면 출석이에요.`],
    STREAK_SOLVE: [
      '🔥',
      '오늘 연속 이어가기',
      `오늘 서로 다른 문제 ${daily}개를 풀면 연속이 이어져요.`,
    ],
  }
  const [icon, label, base] = byType[challenge.goalType] ?? byType.SOLVE_COUNT
  return {
    to: area ? { name: 'problems', query: { category: area } } : { name: 'problems' },
    icon,
    label,
    hint: `${area ? `‘${area}’ 문제만 세요. ` : ''}${base}`,
  }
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
    case 'STREAK_SOLVE':
      return `하루 ${challenge.dailyMin ?? 1}문제 · ${n}일 연속`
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
    case 'STREAK_SOLVE':
      return `${area}하루에 서로 다른 문제 ${challenge.dailyMin ?? 1}개 이상 푼 날이 ${n}일 이어지면 완주예요. 하루라도 비면 다시 1일부터 세지만, 가장 길게 이은 기록은 남아요.`
    default:
      return `${area}서로 다른 문제 ${n}개를 풀어요. 같은 문제를 다시 풀어도 한 번만 세요.`
  }
}

/**
 * 완주 인증글 초안 (설계 §15-6, FB5). 게시판 작성 화면이 ?fromChallenge= 로 받은 챌린지에서 만든다.
 * 글 본문은 게시글 화면에서 MathContent text 모드(HTML 이스케이프)로 그려지므로 제목에 특수문자가 있어도 안전하다.
 * @param {object} challenge 상세 응답 (myParticipation 포함)
 * @param {string} origin 링크 앞부분 (window.location.origin)
 */
export function completionShareDraft(challenge, origin = '') {
  const mine = challenge.myParticipation ?? {}
  const tier = tierOf(mine.tier)
  const lines = [
    `‘${challenge.title}’ 챌린지를 완주했어요! 🎉`,
    '',
    `- 목표: ${goalSummary(challenge)}${
      challenge.category && challenge.category !== ALL_CATEGORY ? ` (${challenge.category})` : ''
    }`,
  ]
  if (mine.completedAt) lines.push(`- 완주일: ${String(mine.completedAt).slice(0, 10).replaceAll('-', '.')}`)
  if (tier) lines.push(`- 등급: ${tier.icon} ${tier.label}`)
  lines.push(`- 챌린지 보기: ${origin}/challenges/${challenge.challengeId}`)
  return { boardType: 'FREE', title: `[챌린지 완주] ${challenge.title}`, content: lines.join('\n') }
}

/** 진행률 숫자 → "8%" (소수점은 필요할 때만) */
export const percentText = (rate) => `${Number(rate ?? 0).toFixed(rate % 1 === 0 ? 0 : 1)}%`

const tierOrder = (key) => CHALLENGE_TIERS.findIndex((t) => t.key === key)

/** 둘 중 높은 등급 (없으면 null) */
const higherTier = (a, b) => {
  if (!a) return b ?? null
  if (!b) return a
  return tierOrder(a) >= tierOrder(b) ? a : b
}

/** 여러 응답의 challengeUpdates 를 챌린지별로 합친다 (진단 5문항 등). 마지막 수치 · 완주 여부 · 새 등급을 남긴다. */
export function mergeChallengeUpdates(updates) {
  const byId = new Map()
  for (const u of updates ?? []) {
    const prev = byId.get(u.challengeId)
    byId.set(u.challengeId, {
      ...u,
      currentCount: Math.max(prev?.currentCount ?? 0, u.currentCount),
      newlyCompleted: Boolean(prev?.newlyCompleted || u.newlyCompleted),
      tier: higherTier(prev?.tier, u.tier),
      newTier: higherTier(prev?.newTier, u.newTier),
    })
  }
  return [...byId.values()]
}

/**
 * 문제 제출 · 쌍둥이 극복 응답의 challengeUpdates 로 토스트 문구를 만든다 (§8-6).
 * 완주한 챌린지와 새 등급(§14-3)에 닿은 챌린지는 따로 강조하고(마스터는 완주 토스트 하나로), 나머지는 하나로 묶는다.
 * oneUnit: 이번 요청이 챌린지마다 1개씩 올린 경우(문제 1개 제출) "1개 반영" 으로 적는다.
 * @returns {{ message: string, type: 'info'|'celebrate' }[]}
 */
export function challengeUpdateToasts(updates, { oneUnit = true } = {}) {
  if (!Array.isArray(updates) || updates.length === 0) return []
  const completed = updates.filter((u) => u.newlyCompleted)
  const tiered = updates.filter((u) => !u.newlyCompleted && tierOf(u.newTier))
  const progressed = updates.filter((u) => !u.newlyCompleted && !tierOf(u.newTier))
  const toasts = completed.map((u) => ({
    message: `‘${u.title}’ 챌린지를 완주했어요! 👑`,
    type: 'celebrate',
  }))
  tiered.forEach((u) => {
    const tier = tierOf(u.newTier)
    toasts.push({
      message: `‘${u.title}’ ${tier.label} 달성! ${tier.icon} (${u.currentCount}/${u.targetCount})`,
      type: 'celebrate',
    })
  })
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
