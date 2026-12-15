import { addDays, todayKst } from './challenge'

/**
 * 챌린지 개설 폼의 추천 템플릿 (설계 §15-4, FB3).
 * 폼 기본값 묶음일 뿐이라 API · DB 가 없다. 서버는 지금처럼 POST /api/challenges 본문만 검증한다.
 * 값을 바꾸면 §15-4 검증 통과표와 백엔드 테스트(ChallengeServiceQueryTest 추천 템플릿, T-FB3-2)도 함께 고친다.
 * - category: '전체' 또는 CHALLENGE_CATEGORIES 의 실제 영역 값
 * - days: 시작일(오늘, Q35)부터 세는 기간 일수 (끝 날짜 포함)
 * - dailyMin: 출석 · 연속 유형만 쓴다
 */
export const CHALLENGE_TEMPLATES = [
  {
    key: 'streak7',
    icon: '🔥',
    label: '7일 연속 풀기',
    goalType: 'STREAK_SOLVE',
    category: '전체',
    targetCount: 7,
    dailyMin: 1,
    days: 7,
    title: '7일 연속 문제 풀기',
    description: '하루 한 문제라도 7일 동안 이어 가요.',
  },
  {
    key: 'wrong5',
    icon: '🔁',
    label: '오답 5개 졸업',
    goalType: 'WRONG_RESOLVE',
    category: '전체',
    targetCount: 5,
    days: 14,
    title: '오답 5개 졸업하기',
    description: '오답노트에서 쌍둥이 문제로 5개를 극복해요.',
  },
  {
    key: 'prob20',
    icon: '🎲',
    label: '확률과 통계 20문항',
    goalType: 'SOLVE_COUNT',
    category: '확률과 통계',
    targetCount: 20,
    days: 14,
    title: '확률과 통계 20문항 풀기',
    description: '확률과 통계 문제 20개를 풀어 봐요.',
  },
  {
    key: 'days14',
    icon: '📅',
    label: '매일 3문제 2주 출석',
    goalType: 'STUDY_DAYS',
    category: '전체',
    targetCount: 14,
    dailyMin: 3,
    days: 14,
    title: '매일 3문제 2주 출석',
    description: '하루에 서로 다른 문제 3개 이상 풀면 출석이에요.',
  },
  {
    key: 'geo10',
    icon: '✅',
    label: '기하 정답 10개',
    goalType: 'CORRECT_COUNT',
    category: '기하',
    targetCount: 10,
    days: 14,
    title: '기하 정답 10개 모으기',
    description: '기하 문제를 10개 맞혀 봐요.',
  },
  {
    key: 'month100',
    icon: '📝',
    label: '한 달 100문제',
    goalType: 'SOLVE_COUNT',
    category: '전체',
    targetCount: 100,
    days: 30,
    title: '한 달 100문제 도전',
    description: '30일 동안 서로 다른 문제 100개를 풀어요.',
  },
]

/**
 * 템플릿 → 폼에 채울 값 (시작일 = KST 오늘). 정원 · 이미지는 건드리지 않는다.
 * dailyMin 은 출석 · 연속 유형이 아니면 폼 기본값(3)을 그대로 둔다.
 */
export function templateToForm(template, today = todayKst(), currentDailyMin = 3) {
  return {
    goalType: template.goalType,
    category: template.category,
    targetCount: template.targetCount,
    dailyMin: template.dailyMin ?? currentDailyMin,
    startDate: today,
    endDate: addDays(today, template.days - 1),
    title: template.title,
    description: template.description,
  }
}

/** 지금 폼 값이 템플릿 값과 그대로인가 (칩 선택 표시, 고치면 해제된다) */
export function matchesTemplate(form, template, today = todayKst()) {
  const values = templateToForm(template, today, form.dailyMin)
  return Object.entries(values).every(([key, value]) => String(form[key]) === String(value))
}
