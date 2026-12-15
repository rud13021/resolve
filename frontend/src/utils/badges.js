/**
 * Re:Solve 성취 뱃지 & 학습자 등급 계산 엔진
 * - 일반 성취 뱃지 34종 (풀이/습관 · 오답/Vision · AI/트레일 · 정확도 · 챌린지 · 아케이드)
 * - 수학 영역·개념별 승급형 마스터 뱃지 (trails + categoryBalances 동적 결합)
 */

export const TIER_META = {
  MASTER: { key: 'MASTER', label: '마스터', points: 100, order: 4 },
  GOLD: { key: 'GOLD', label: '골드', points: 50, order: 3 },
  SILVER: { key: 'SILVER', label: '실버', points: 25, order: 2 },
  BRONZE: { key: 'BRONZE', label: '브론즈', points: 10, order: 1 },
}

export const BADGE_CATEGORIES = [
  { key: 'ALL', label: '전체' },
  { key: 'HABIT', label: '풀이·습관' },
  { key: 'CLINIC', label: '오답·Vision' },
  { key: 'AI_TRAIL', label: 'AI·트레일' },
  { key: 'CHALLENGE', label: '챌린지' },
  { key: 'DOMAIN', label: '영역·개념 마스터' },
  { key: 'ARCADE', label: '아케이드' },
]

const RANK_LEVELS = [
  { level: 1, title: '개념 입문자', minPts: 0 },
  { level: 2, title: '개념 탐험가', minPts: 60 },
  { level: 3, title: '오답 해결사', minPts: 160 },
  { level: 4, title: '지식 그래프 항해사', minPts: 320 },
  { level: 5, title: '메타인지 설계자', minPts: 550 },
  { level: 6, title: 'Re:Solve 마스터', minPts: 850 },
]

const DOMAIN_VISUALS = {
  '문자와 식': { icon: '🔤', tone: 'blue' },
  '문자와 식(대수)': { icon: '🧮', tone: 'blue' },
  '확률과 통계': { icon: '🎲', tone: 'violet' },
  '수와 연산': { icon: '🔢', tone: 'emerald' },
  기하: { icon: '📐', tone: 'amber' },
  함수: { icon: '📈', tone: 'blue' },
  '함수와 수열': { icon: '📊', tone: 'violet' },
  미적분: { icon: '∫', tone: 'amber' },
  '고등심화(대수/미적분)': { icon: '⚡', tone: 'violet' },
  '대학수학(미적분/선형대수)': { icon: '🎓', tone: 'blue' },
  '대학수학(현대대수)': { icon: '🏛️', tone: 'emerald' },
}

function normalizeYmd(raw) {
  if (!raw) return ''
  const match = String(raw)
    .trim()
    .match(/^(\d{4}-\d{2}-\d{2})/)
  return match ? match[1] : ''
}

function ymdToUtcDay(ymd) {
  const [y, m, d] = ymd.split('-').map(Number)
  return Math.floor(Date.UTC(y, m - 1, d) / 86400000)
}

/**
 * 학습 세션 목록 + 최근 7일 추이에서 최장 연속 학습일 계산
 * (오늘 아직 안 풀어서 current streak가 0이 되어도 과거 달성한 최장 스트릭을 보존)
 */
export function calculateLongestStreak(studyLogs = [], recentTrends = [], currentStreak = 0) {
  const activeDates = new Set()

  for (const log of studyLogs) {
    const ymd = normalizeYmd(log?.studyDate ?? log?.createdAt)
    if (!ymd) continue
    const solved = Number(log?.solvedCount ?? 0)
    if (solved > 0 || log?.logId != null) {
      activeDates.add(ymd)
    }
  }

  for (const trend of recentTrends) {
    const ymd = normalizeYmd(trend?.studyDate)
    if (ymd && Number(trend?.solvedCount || 0) > 0) {
      activeDates.add(ymd)
    }
  }

  if (activeDates.size === 0) return Number(currentStreak || 0)

  const sortedDays = [...activeDates].map(ymdToUtcDay).sort((a, b) => a - b)
  let longest = 1
  let run = 1
  for (let i = 1; i < sortedDays.length; i++) {
    if (sortedDays[i] === sortedDays[i - 1] + 1) {
      run += 1
      if (run > longest) longest = run
    } else if (sortedDays[i] > sortedDays[i - 1] + 1) {
      run = 1
    }
  }

  return Math.max(longest, Number(currentStreak || 0))
}

function pct(current, target) {
  if (!target || target <= 0) return 100
  return Math.min(100, Math.max(0, Math.round((current / target) * 100)))
}

function buildDomainBadges(categoryBalances = [], trails = []) {
  const balanceMap = new Map()
  for (const b of categoryBalances) {
    if (b?.category) balanceMap.set(b.category, b)
  }

  const trailMap = new Map()
  for (const t of trails) {
    if (t?.category) trailMap.set(t.category, t)
  }

  const allCategories = [...new Set([...balanceMap.keys(), ...trailMap.keys()])]

  return allCategories.map((category) => {
    const bal = balanceMap.get(category)
    const tr = trailMap.get(category)
    const solved = Number(bal?.solvedCount || 0)
    const acc = Number(bal?.accuracyRate || 0)
    const mastered = Number(tr?.masteredConcepts || 0)
    const totalConcepts = Number(tr?.totalConcepts || 0)
    const progressRate = Number(tr?.progressRate || 0)

    let unlocked
    let tier
    let desc
    let progressPct
    let progressText

    if (progressRate >= 50 || mastered >= 5) {
      unlocked = true
      tier = 'MASTER'
      desc = `개념 ${mastered}개 정복 · 트레일 ${progressRate}% 달성`
      progressPct = 100
      progressText = `마스터 등급 (${mastered}/${totalConcepts || mastered}개념)`
    } else if (mastered >= 3 || (solved >= 10 && acc >= 80)) {
      unlocked = true
      tier = 'GOLD'
      desc = '다음 승급(마스터): 개념 5개 정복 또는 트레일 50%'
      progressPct = Math.min(99, Math.max(pct(mastered, 5), pct(progressRate, 50)))
      progressText = `${mastered}/5개념 · 트레일 ${progressRate}%`
    } else if (mastered >= 1 || (solved >= 5 && acc >= 70)) {
      unlocked = true
      tier = 'SILVER'
      desc = '다음 승급(골드): 개념 3개 정복 또는 10문항·80%'
      progressPct = Math.min(
        99,
        Math.max(pct(mastered, 3), Math.min(pct(solved, 10), pct(acc, 80))),
      )
      progressText = `${mastered}/3개념 · ${solved}문항 (${acc}%)`
    } else if (solved >= 2) {
      unlocked = true
      tier = 'BRONZE'
      desc = '다음 승급(실버): 개념 1개 정복 또는 5문항·70%'
      progressPct = Math.min(99, Math.max(pct(mastered, 1), Math.min(pct(solved, 5), pct(acc, 70))))
      progressText = `${solved}문항 · 정답률 ${acc}%`
    } else {
      unlocked = false
      tier = 'BRONZE'
      desc = `${category} 영역 2문항 이상 풀이 시 브론즈 획득`
      progressPct = pct(solved, 2)
      progressText = `${solved} / 2문항`
    }

    const visual = DOMAIN_VISUALS[category] || { icon: '📘', tone: 'blue' }

    return {
      id: `domain-${category}`,
      group: 'DOMAIN',
      isDomain: true,
      icon: visual.icon,
      tone: visual.tone,
      tier,
      title: `${category}`,
      shortTitle: category.length > 9 ? `${category.slice(0, 8)}…` : category,
      desc,
      unlocked,
      progressPct,
      progressText,
      to: { name: 'trail-detail', params: { category } },
      cta: unlocked ? '트레일 승급 도전' : '영역 학습 시작',
    }
  })
}

export function computeBadgeSystem({
  arcadeStats = null,
  overview,
  studyLogs = [],
  trails = [],
  reports = [],
  ragTutorCount = 0,
  isPro = false,
  // 챌린지 완주 수 (GET /api/challenges?joined=true&myStatus=COMPLETED, 생략해도 동작)
  challengeStats = { completedCount: 0, officialCompletedCount: 0 },
}) {
  const s = overview?.summary || {}
  const categoryBalances = overview?.categoryBalances || []
  const recentTrends = overview?.recentTrends || []

  const solved = Number(s.totalSolvedCount || 0)
  const acc = Number(s.overallAccuracyRate || 0)
  const todaySolved = Number(s.todaySolvedCount || 0)
  const dailyGoal = Math.max(1, Number(s.dailyGoalCount || 5))
  const dailyRate = Number(s.dailyGoalRate || 0)
  const currentStreak = Number(s.streakDays || 0)
  const longestStreak = calculateLongestStreak(studyLogs, recentTrends, currentStreak)
  const resolved = Number(s.resolvedWrongCount || 0)
  const unresolved = Number(s.unresolvedWrongCount || 0)
  const visionCount = Number(s.visionGradingCount || 0)
  const avgVision = s.avgVisionPartialScore != null ? Number(s.avgVisionPartialScore) : 0
  const masteredConcepts = trails.reduce((sum, t) => sum + Number(t?.masteredConcepts || 0), 0)
  const reportCount = Array.isArray(reports) ? reports.length : 0
  const tutorCount = Number(ragTutorCount || 0)
  const touchedDomains = categoryBalances.filter((c) => Number(c?.solvedCount || 0) > 0).length
  const diagnosticCount = studyLogs.filter((l) => String(l?.title || '').includes('진단')).length
  const challengeDone = Number(challengeStats?.completedCount || 0)
  const officialDone = Number(challengeStats?.officialCompletedCount || 0)
  const memoCount = studyLogs.filter((l) => String(l?.memo || '').trim().length > 0).length
  const arc = arcadeStats || {}
  const arcModesCleared = [
    Number(arc.mathleWins || 0) > 0,
    Number(arc.graphClears || 0) > 0,
    Number(arc.geoClears || 0) > 0,
    Number(arc.statsClears || 0) > 0,
    Number(arc.sprintBestScore || 0) >= 50,
  ].filter(Boolean).length
  const arcTotalClears =
    Number(arc.mathleWins || 0) +
    Number(arc.graphClears || 0) +
    Number(arc.geoClears || 0) +
    Number(arc.statsClears || 0)
  const generalBadges = [
    // ── 풀이 · 습관 ──
    {
      id: 'solve-1',
      group: 'HABIT',
      icon: '🚀',
      tone: 'blue',
      tier: 'BRONZE',
      title: '첫 걸음 돌파',
      shortTitle: '첫 걸음 돌파',
      desc: '수학 문제 1문항 이상 풀기',
      unlocked: solved >= 1,
      progressPct: pct(solved, 1),
      progressText: `${Math.min(solved, 1)} / 1문항`,
      to: { name: 'problems' },
      cta: '문제 풀러 가기',
    },
    {
      id: 'solve-10',
      group: 'HABIT',
      icon: '⚡',
      tone: 'blue',
      tier: 'BRONZE',
      title: '수학 워밍업',
      shortTitle: '수학 워밍업',
      desc: '누적 10문항 이상 풀이 달성',
      unlocked: solved >= 10,
      progressPct: pct(solved, 10),
      progressText: `${Math.min(solved, 10)} / 10문항`,
      to: { name: 'problems' },
      cta: '문제 풀러 가기',
    },
    {
      id: 'solve-30',
      group: 'HABIT',
      icon: '🏃',
      tone: 'blue',
      tier: 'SILVER',
      title: '꾸준한 도전자',
      shortTitle: '꾸준한 도전자',
      desc: '누적 30문항 이상 풀이 달성',
      unlocked: solved >= 30,
      progressPct: pct(solved, 30),
      progressText: `${Math.min(solved, 30)} / 30문항`,
      to: { name: 'problems' },
      cta: '30문항 도전',
    },
    {
      id: 'solve-50',
      group: 'HABIT',
      icon: '🏅',
      tone: 'amber',
      tier: 'GOLD',
      title: '수학 러너',
      shortTitle: '수학 러너',
      desc: '누적 50문항 이상 풀이 달성',
      unlocked: solved >= 50,
      progressPct: pct(solved, 50),
      progressText: `${Math.min(solved, 50)} / 50문항`,
      to: { name: 'problems' },
      cta: '50문항 도전',
    },
    {
      id: 'solve-100',
      group: 'HABIT',
      icon: '👑',
      tone: 'violet',
      tier: 'MASTER',
      title: '백문항 돌파',
      shortTitle: '백문항 돌파',
      desc: '누적 100문항 이상 풀이 정복',
      unlocked: solved >= 100,
      progressPct: pct(solved, 100),
      progressText: `${Math.min(solved, 100)} / 100문항`,
      to: { name: 'problems' },
      cta: '100문항 도전',
    },
    {
      id: 'daily-goal',
      group: 'HABIT',
      icon: '🎯',
      tone: 'emerald',
      tier: 'BRONZE',
      title: '오늘 목표 완주',
      shortTitle: '오늘 목표 완주',
      desc: `일일 목표 ${dailyGoal}문항 100% 달성`,
      unlocked: dailyRate >= 100 || todaySolved >= dailyGoal,
      progressPct: pct(todaySolved, dailyGoal),
      progressText: `${todaySolved} / ${dailyGoal}문항`,
      to: { name: 'problems' },
      cta: '오늘 목표 채우기',
    },
    {
      id: 'streak-3',
      group: 'HABIT',
      icon: '🔥',
      tone: 'amber',
      tier: 'SILVER',
      title: '작심삼일 격파',
      shortTitle: '작심삼일 격파',
      desc: '최장 3일 연속 학습 스트릭 달성',
      unlocked: longestStreak >= 3,
      progressPct: pct(longestStreak, 3),
      progressText: `최장 ${Math.min(longestStreak, 3)} / 3일 연속`,
      to: { name: 'problems' },
      cta: '스트릭 쌓기',
    },
    {
      id: 'streak-7',
      group: 'HABIT',
      icon: '🌟',
      tone: 'amber',
      tier: 'GOLD',
      title: '1주일 수학 루틴',
      shortTitle: '1주일 루틴',
      desc: '최장 7일 연속 학습 스트릭 달성',
      unlocked: longestStreak >= 7,
      progressPct: pct(longestStreak, 7),
      progressText: `최장 ${Math.min(longestStreak, 7)} / 7일 연속`,
      to: { name: 'problems' },
      cta: '주간 스트릭 도전',
    },
    {
      id: 'streak-14',
      group: 'HABIT',
      icon: '🏆',
      tone: 'violet',
      tier: 'MASTER',
      title: '2주 몰입 습관',
      shortTitle: '2주 몰입 습관',
      desc: '최장 14일 연속 학습 스트릭 달성',
      unlocked: longestStreak >= 14,
      progressPct: pct(longestStreak, 14),
      progressText: `최장 ${Math.min(longestStreak, 14)} / 14일 연속`,
      to: { name: 'problems' },
      cta: '연속 학습 이어가기',
    },
    {
      id: 'memo-3',
      group: 'HABIT',
      icon: '📝',
      tone: 'emerald',
      tier: 'SILVER',
      title: '메타인지 기록가',
      shortTitle: '메타인지 기록가',
      desc: '학습 일지 회고 메모 3건 이상 작성',
      unlocked: memoCount >= 3,
      progressPct: pct(memoCount, 3),
      progressText: `${Math.min(memoCount, 3)} / 3건 작성`,
      to: { name: 'dashboard', query: { tab: 'logs' } },
      cta: '학습 일지 쓰기',
    },

    // ── 오답 클리닉 · Vision 채점 ──
    {
      id: 'clinic-1',
      group: 'CLINIC',
      icon: '🩺',
      tone: 'emerald',
      tier: 'BRONZE',
      title: '오답 클리닉 졸업',
      shortTitle: '오답 졸업',
      desc: '쌍둥이 문제로 오답 극복 인증 1건 이상',
      unlocked: resolved >= 1,
      progressPct: pct(resolved, 1),
      progressText: `${resolved}건 극복`,
      to: { name: 'wrong-notes' },
      cta: '오답 클리닉으로',
    },
    {
      id: 'clinic-5',
      group: 'CLINIC',
      icon: '🛡️',
      tone: 'emerald',
      tier: 'SILVER',
      title: '오답 사냥꾼',
      shortTitle: '오답 사냥꾼',
      desc: '쌍둥이 극복 인증 누적 5건 이상',
      unlocked: resolved >= 5,
      progressPct: pct(resolved, 5),
      progressText: `${Math.min(resolved, 5)} / 5건 극복`,
      to: { name: 'wrong-notes' },
      cta: '오답 정복하기',
    },
    {
      id: 'clinic-10',
      group: 'CLINIC',
      icon: '⚔️',
      tone: 'amber',
      tier: 'GOLD',
      title: '구멍 박멸자',
      shortTitle: '구멍 박멸자',
      desc: '쌍둥이 극복 인증 누적 10건 이상',
      unlocked: resolved >= 10,
      progressPct: pct(resolved, 10),
      progressText: `${Math.min(resolved, 10)} / 10건 극복`,
      to: { name: 'wrong-notes' },
      cta: '오답 클리닉으로',
    },
    {
      id: 'clinic-clean',
      group: 'CLINIC',
      icon: '✨',
      tone: 'emerald',
      tier: 'MASTER',
      title: '클린 오답노트',
      shortTitle: '클린 오답노트',
      desc: '극복 1건 이상 & 미극복 오답 0건 달성',
      unlocked: resolved >= 1 && unresolved === 0,
      progressPct:
        resolved === 0 ? 0 : unresolved === 0 ? 100 : pct(resolved, resolved + unresolved),
      progressText:
        resolved === 0
          ? '먼저 1건 이상 극복하세요'
          : unresolved === 0
            ? '미극복 오답 0건!'
            : `미극복 ${unresolved}건 남음`,
      to: { name: 'wrong-notes' },
      cta: '남은 오답 비우기',
    },
    {
      id: 'vision-1',
      group: 'CLINIC',
      icon: '✍️',
      tone: 'violet',
      tier: 'BRONZE',
      title: '손글씨 첨삭 입문',
      shortTitle: '손글씨 입문',
      desc: 'Vision AI 손글씨 과정 채점 1회 이상',
      unlocked: visionCount >= 1,
      progressPct: pct(visionCount, 1),
      progressText: `${visionCount}회 완료`,
      to: { name: 'problems' },
      cta: '풀이 사진 채점',
    },
    {
      id: 'vision-5',
      group: 'CLINIC',
      icon: '📸',
      tone: 'violet',
      tier: 'SILVER',
      title: '손글씨 노트 장인',
      shortTitle: '노트 장인',
      desc: 'Vision AI 손글씨 과정 채점 5회 이상',
      unlocked: visionCount >= 5,
      progressPct: pct(visionCount, 5),
      progressText: `${Math.min(visionCount, 5)} / 5회 완료`,
      to: { name: 'problems' },
      cta: '과정 채점하기',
    },
    {
      id: 'vision-ace',
      group: 'CLINIC',
      icon: '🎖️',
      tone: 'amber',
      tier: 'GOLD',
      title: '서술형 에이스',
      shortTitle: '서술형 에이스',
      desc: 'Vision 채점 3회 이상 & 평균 80점 이상',
      unlocked: visionCount >= 3 && avgVision >= 80,
      progressPct: visionCount < 3 ? Math.round((visionCount / 3) * 60) : pct(avgVision, 80),
      progressText:
        visionCount < 3
          ? `${visionCount}/3회 · 평균 ${avgVision}점`
          : `평균 ${avgVision}점 (${visionCount}회)`,
      to: { name: 'problems' },
      cta: '서술형 도전',
    },

    // ── AI 코칭 · 개념 트레일 · 실력 ──
    {
      id: 'diag-1',
      group: 'AI_TRAIL',
      icon: '🧭',
      tone: 'blue',
      tier: 'BRONZE',
      title: '첫 개념 진단',
      shortTitle: '첫 개념 진단',
      desc: '3분 빠른 개념 진단 1회 이상 완료',
      unlocked: diagnosticCount >= 1,
      progressPct: pct(diagnosticCount, 1),
      progressText: `${diagnosticCount}회 완료`,
      to: { name: 'diagnostic' },
      cta: '3분 진단 받기',
    },
    {
      id: 'tutor-1',
      group: 'AI_TRAIL',
      icon: '🤖',
      tone: 'violet',
      tier: 'BRONZE',
      title: 'AI 튜터 질문왕',
      shortTitle: 'AI 튜터 질문',
      desc: '선수 개념 역추적 RAG 튜터 1회 이상 이용',
      unlocked: tutorCount >= 1,
      progressPct: pct(tutorCount, 1),
      progressText: `${tutorCount}회 이용`,
      to: { name: 'problems' },
      cta: 'AI 튜터에게 질문',
    },
    {
      id: 'report-1',
      group: 'AI_TRAIL',
      icon: '🧠',
      tone: 'amber',
      tier: 'SILVER',
      title: '메타인지 전략가',
      shortTitle: '메타인지 전략',
      desc: 'AI 주간 메타인지 리포트 1회 이상 생성',
      unlocked: reportCount >= 1,
      progressPct: pct(reportCount, 1),
      progressText: `${reportCount}건 생성`,
      to: { name: 'dashboard', query: { tab: 'report' } },
      cta: '주간 리포트 열기',
    },
    {
      id: 'trail-1',
      group: 'AI_TRAIL',
      icon: '🌱',
      tone: 'emerald',
      tier: 'BRONZE',
      title: '첫 개념 정복',
      shortTitle: '첫 개념 정복',
      desc: '개념 트레일 1개 이상 개념 정복 완료',
      unlocked: masteredConcepts >= 1,
      progressPct: pct(masteredConcepts, 1),
      progressText: `${Math.min(masteredConcepts, 1)} / 1개념`,
      to: { name: 'trails' },
      cta: '트레일 열기',
    },
    {
      id: 'trail-3',
      group: 'AI_TRAIL',
      icon: '🗺️',
      tone: 'violet',
      tier: 'SILVER',
      title: '개념 트레일 탐험가',
      shortTitle: '트레일 탐험가',
      desc: '개념 트레일 3개 이상 개념 정복 완료',
      unlocked: masteredConcepts >= 3,
      progressPct: pct(masteredConcepts, 3),
      progressText: `${Math.min(masteredConcepts, 3)} / 3개념`,
      to: { name: 'trails' },
      cta: '트레일 열기',
    },
    {
      id: 'trail-10',
      group: 'AI_TRAIL',
      icon: '🏔️',
      tone: 'amber',
      tier: 'GOLD',
      title: '개념 정복자',
      shortTitle: '개념 정복자',
      desc: '개념 트레일 10개 이상 개념 정복 완료',
      unlocked: masteredConcepts >= 10,
      progressPct: pct(masteredConcepts, 10),
      progressText: `${Math.min(masteredConcepts, 10)} / 10개념`,
      to: { name: 'trails' },
      cta: '트레일 정복하기',
    },
    {
      id: 'all-round-3',
      group: 'AI_TRAIL',
      icon: '🌐',
      tone: 'blue',
      tier: 'SILVER',
      title: '멀티 영역 탐험가',
      shortTitle: '멀티 탐험가',
      desc: '3개 이상 수학 영역 풀이 경험 달성',
      unlocked: touchedDomains >= 3,
      progressPct: pct(touchedDomains, 3),
      progressText: `${touchedDomains} / 3영역`,
      to: { name: 'trails' },
      cta: '새 영역 도전',
    },
    {
      id: 'acc-70',
      group: 'AI_TRAIL',
      icon: '🎯',
      tone: 'blue',
      tier: 'SILVER',
      title: '안정적 풀이력',
      shortTitle: '안정적 풀이력',
      desc: '누적 10문항 이상 & 정답률 70% 이상',
      unlocked: solved >= 10 && acc >= 70,
      progressPct: solved < 10 ? Math.round((solved / 10) * 60) : pct(acc, 70),
      progressText: solved < 10 ? `${solved}/10문항 · ${acc}%` : `정답률 ${acc}%`,
      to: { name: 'problems' },
      cta: '실력 다지기',
    },
    {
      id: 'acc-85',
      group: 'AI_TRAIL',
      icon: '💎',
      tone: 'violet',
      tier: 'MASTER',
      title: '정확도 마스터',
      shortTitle: '정확도 마스터',
      desc: '누적 20문항 이상 & 정답률 85% 이상',
      unlocked: solved >= 20 && acc >= 85,
      progressPct: solved < 20 ? Math.round((solved / 20) * 60) : pct(acc, 85),
      progressText: solved < 20 ? `${solved}/20문항 · ${acc}%` : `정답률 ${acc}%`,
      to: { name: 'problems' },
      cta: '정확도 높이기',
    },
    {
      id: 'membership-pro',
      group: 'AI_TRAIL',
      icon: '✦',
      tone: 'violet',
      tier: 'GOLD',
      title: 'Re:Solve PRO',
      shortTitle: 'Re:Solve PRO',
      desc: 'Re:Solve PRO 무제한 패스 활성화 시 획득하는 스페셜 뱃지',
      unlocked: Boolean(isPro),
      progressPct: isPro ? 100 : 0,
      progressText: isPro ? 'PRO 멤버십 활성 중' : 'PRO 패스 구독 시 해금',
      to: { name: 'pricing' },
      cta: isPro ? '멤버십 관리' : 'PRO 알아보기',
    },
    {
      id: 'challenge-1',
      group: 'CHALLENGE',
      icon: '🏁',
      tone: 'emerald',
      tier: 'BRONZE',
      title: '첫 완주',
      shortTitle: '첫 완주',
      desc: '학습 챌린지 1개 완주하기',
      unlocked: challengeDone >= 1,
      progressPct: pct(challengeDone, 1),
      progressText: `${Math.min(challengeDone, 1)} / 1개`,
      to: { name: 'challenges' },
      cta: '챌린지 둘러보기',
    },
    {
      id: 'challenge-3',
      group: 'CHALLENGE',
      icon: '🔥',
      tone: 'amber',
      tier: 'SILVER',
      title: '꾸준함의 증명',
      shortTitle: '꾸준함의 증명',
      desc: '학습 챌린지 3개 완주하기',
      unlocked: challengeDone >= 3,
      progressPct: pct(challengeDone, 3),
      progressText: `${Math.min(challengeDone, 3)} / 3개`,
      to: { name: 'challenges' },
      cta: '챌린지 둘러보기',
    },
    {
      id: 'challenge-10',
      group: 'CHALLENGE',
      icon: '🏆',
      tone: 'violet',
      tier: 'GOLD',
      title: '챌린지 마스터',
      shortTitle: '챌린지 마스터',
      desc: '학습 챌린지 10개 완주하기',
      unlocked: challengeDone >= 10,
      progressPct: pct(challengeDone, 10),
      progressText: `${Math.min(challengeDone, 10)} / 10개`,
      to: { name: 'challenges' },
      cta: '챌린지 둘러보기',
    },
    {
      id: 'challenge-official',
      group: 'CHALLENGE',
      icon: '★',
      tone: 'blue',
      tier: 'GOLD',
      title: '공식 챌린지 완주자',
      shortTitle: '공식 챌린지 완주자',
      desc: '공식 챌린지 1개 완주하기',
      unlocked: officialDone >= 1,
      progressPct: pct(officialDone, 1),
      progressText: `${Math.min(officialDone, 1)} / 1개`,
      to: { name: 'challenges' },
      cta: '공식 챌린지 보기',
    },
    // 아케이드
    {
      id: 'arcade-1',
      group: 'ARCADE',
      icon: '🎮',
      tone: 'blue',
      tier: 'BRONZE',
      title: '아케이드 워밍업',
      shortTitle: '아케이드 입문',
      desc: '수학 사고력 아케이드 1회 이상 플레이',
      unlocked: Number(arc.totalPlayed || 0) >= 1,
      progressPct: pct(Number(arc.totalPlayed || 0), 1),
      progressText: `${Math.min(Number(arc.totalPlayed || 0), 1)} / 1회`,
      to: { name: 'arcade' },
      cta: '아케이드 열기',
    },
    {
      id: 'arcade-multi',
      group: 'ARCADE',
      icon: '🧩',
      tone: 'violet',
      tier: 'SILVER',
      title: '멀티 사고력 탐험가',
      shortTitle: '멀티 사고력',
      desc: '아케이드 5종 중 3종 이상 클리어(스프린트 50점+)',
      unlocked: arcModesCleared >= 3,
      progressPct: pct(arcModesCleared, 3),
      progressText: `${arcModesCleared} / 3종 달성`,
      to: { name: 'arcade' },
      cta: '다른 게임 도전',
    },
    {
      id: 'arcade-master',
      group: 'ARCADE',
      icon: '🕹️',
      tone: 'amber',
      tier: 'GOLD',
      title: '수학 아케이드 마스터',
      shortTitle: '아케이드 마스터',
      desc: '워들·그래프·도형·통계 누적 5회 클리어 또는 스프린트 100점+',
      unlocked: arcTotalClears >= 5 || Number(arc.sprintBestScore || 0) >= 100,
      progressPct: Math.max(pct(arcTotalClears, 5), pct(Number(arc.sprintBestScore || 0), 100)),
      progressText: `클리어 ${arcTotalClears}/5 · 스프린트 ${Number(arc.sprintBestScore || 0)}점`,
      to: { name: 'arcade' },
      cta: '기록 경신하기',
    },
  ]

  const domainBadges = buildDomainBadges(categoryBalances, trails)
  const allBadges = [...generalBadges, ...domainBadges]

  const unlockedBadges = allBadges.filter((b) => b.unlocked)
  const totalPoints = unlockedBadges.reduce((sum, b) => sum + (TIER_META[b.tier]?.points || 10), 0)

  const tierCounts = { MASTER: 0, GOLD: 0, SILVER: 0, BRONZE: 0 }
  for (const b of unlockedBadges) {
    if (tierCounts[b.tier] != null) tierCounts[b.tier] += 1
  }

  let currentRank = RANK_LEVELS[0]
  let nextRank = RANK_LEVELS[1] || null
  for (let i = 0; i < RANK_LEVELS.length; i++) {
    if (totalPoints >= RANK_LEVELS[i].minPts) {
      currentRank = RANK_LEVELS[i]
      nextRank = RANK_LEVELS[i + 1] || null
    }
  }

  const rankProgressPct = nextRank
    ? pct(totalPoints - currentRank.minPts, nextRank.minPts - currentRank.minPts)
    : 100

  // 요약 화면 미리보기용 대표 메달 9개 (높은 티어 획득 뱃지 우선)
  const showcaseBadges = [...unlockedBadges]
    .sort((a, b) => {
      const tierDiff = (TIER_META[b.tier]?.order || 0) - (TIER_META[a.tier]?.order || 0)
      if (tierDiff !== 0) return tierDiff
      return Number(Boolean(b.isDomain)) - Number(Boolean(a.isDomain))
    })
    .slice(0, 9)

  return {
    allBadges,
    generalBadges,
    domainBadges,
    unlockedBadges,
    unlockedCount: unlockedBadges.length,
    totalCount: allBadges.length,
    totalPoints,
    tierCounts,
    currentRank,
    nextRank,
    rankProgressPct,
    longestStreak,
    showcaseBadges,
  }
}
