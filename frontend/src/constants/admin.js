// 관리자 화면 공통 상수

/** 사이드바 메뉴. name 은 라우트 이름, match 는 이 메뉴로 강조할 라우트 이름들 */
export const ADMIN_MENUS = [
  { name: 'admin-dashboard', label: '대시보드', icon: 'dashboard', match: ['admin-dashboard'] },
  { name: 'admin-members', label: '회원 관리', icon: 'members', match: ['admin-members'] },
  {
    name: 'admin-boards',
    label: '커뮤니티 관리',
    icon: 'boards',
    match: ['admin-boards', 'admin-notice-new'],
  },
  { name: 'admin-reports', label: '신고 처리', icon: 'reports', match: ['admin-reports'] },
  {
    name: 'admin-problems',
    label: '문제 관리',
    icon: 'problems',
    match: ['admin-problems', 'admin-problem-edit'],
  },
  { name: 'admin-ai', label: 'AI 모니터링', icon: 'ai', match: ['admin-ai'] },
  { name: 'admin-learning', label: '학습 통계', icon: 'learning', match: ['admin-learning'] },
  {
    name: 'admin-challenges',
    label: '챌린지 관리',
    icon: 'challenges',
    match: ['admin-challenges', 'admin-challenge-new'],
  },
  { name: 'admin-payments', label: '결제 조회', icon: 'payments', match: ['admin-payments'] },
  { name: 'admin-operations', label: '운영 도구', icon: 'operations', match: ['admin-operations'] },
  { name: 'admin-audit-logs', label: '활동 로그', icon: 'audit', match: ['admin-audit-logs'] },
]

// 회원 상태 · 가입 방식 · 권한 (백엔드 Member 상수와 동일)
export const MEMBER_STATUSES = [
  { value: 'ACTIVE', label: '활성', tone: 'success' },
  { value: 'SUSPENDED', label: '정지', tone: 'danger' },
  { value: 'INACTIVE', label: '탈퇴', tone: 'muted' },
]
export const MEMBER_PROVIDERS = [
  { value: 'LOCAL', label: '이메일' },
  { value: 'GOOGLE', label: 'Google' },
]
export const MEMBER_ROLES = [
  { value: 'ROLE_USER', label: '일반' },
  { value: 'ROLE_ADMIN', label: '관리자' },
]

export const labelOf = (list, value) => list.find((item) => item.value === value)?.label ?? value

/** 정지 사유 최대 길이 (백엔드 AdminMemberStatusRequest 와 동일) */
export const SUSPEND_REASON_MAX = 200

/* ───── AI 모니터링 (백엔드 AiCallType 과 동일) ───── */
export const AI_CALL_TYPES = [
  { value: 'RAG_TUTOR', label: 'RAG 튜터' },
  { value: 'VISION_GRADING', label: '손글씨 채점' },
  { value: 'WEEKLY_REPORT', label: '주간 리포트' },
]

/** used_model 앞부분(provider) → 이름. gms 가 기본, 나머지는 폴백 */
export const AI_PROVIDERS = [
  { value: 'gms', label: 'SSAFY GMS (기본)' },
  { value: 'gateway', label: 'Gemini Gateway (폴백 1)' },
  { value: 'gemini', label: 'Gemini API (폴백 2)' },
  { value: 'unknown', label: '알 수 없음' },
]

/* ───── 관리자 활동 로그 (백엔드 AdminActionType 과 동일) ───── */
export const ADMIN_TARGET_TYPES = [
  { value: 'MEMBER', label: '회원' },
  { value: 'BOARD', label: '게시글' },
  { value: 'COMMENT', label: '댓글' },
  { value: 'PROBLEM', label: '문제' },
  { value: 'PROBLEM_REPORT', label: '문제 오류 신고' },
  { value: 'CHALLENGE', label: '챌린지' },
  { value: 'SITE_NOTICE', label: '공지 배너' },
  { value: 'BANNED_WORD', label: '금칙어' },
]

/** tone 은 AdminStatusBadge 색 (danger: 제재 · 삭제, success: 해제 · 복구) */
export const ADMIN_ACTION_TYPES = [
  { value: 'MEMBER_SUSPEND', label: '회원 정지', tone: 'danger' },
  { value: 'MEMBER_UNSUSPEND', label: '정지 해제', tone: 'success' },
  { value: 'BOARD_HIDE', label: '글 숨김', tone: 'warn' },
  { value: 'BOARD_UNHIDE', label: '글 숨김 해제', tone: 'success' },
  { value: 'BOARD_DELETE', label: '글 삭제', tone: 'danger' },
  { value: 'COMMENT_HIDE', label: '댓글 숨김', tone: 'warn' },
  { value: 'COMMENT_UNHIDE', label: '댓글 숨김 해제', tone: 'success' },
  { value: 'COMMENT_DELETE', label: '댓글 삭제', tone: 'danger' },
  { value: 'NOTICE_SET', label: '공지 고정', tone: 'primary' },
  { value: 'NOTICE_UNSET', label: '공지 해제', tone: 'muted' },
  { value: 'NOTICE_CREATE', label: '공지 작성', tone: 'primary' },
  { value: 'REPORT_RESOLVE', label: '신고 처리', tone: 'warn' },
  { value: 'REPORT_REJECT', label: '신고 반려', tone: 'muted' },
  { value: 'PROBLEM_UPDATE', label: '문제 수정', tone: 'primary' },
  { value: 'PROBLEM_ACTIVATE', label: '문제 활성화', tone: 'success' },
  { value: 'PROBLEM_DEACTIVATE', label: '문제 비활성화', tone: 'warn' },
  { value: 'PROBLEM_REPORT_RESOLVE', label: '오류 신고 처리', tone: 'primary' },
  { value: 'PROBLEM_REPORT_REJECT', label: '오류 신고 반려', tone: 'muted' },
  { value: 'CHALLENGE_CREATE', label: '공식 챌린지 개설', tone: 'primary' },
  { value: 'CHALLENGE_CLOSE', label: '챌린지 종료', tone: 'warn' },
  { value: 'CHALLENGE_DELETE', label: '챌린지 삭제', tone: 'danger' },
  { value: 'SITE_NOTICE_CREATE', label: '배너 등록', tone: 'primary' },
  { value: 'SITE_NOTICE_UPDATE', label: '배너 수정', tone: 'primary' },
  { value: 'SITE_NOTICE_DELETE', label: '배너 삭제', tone: 'danger' },
  { value: 'BANNED_WORD_ADD', label: '금칙어 등록', tone: 'primary' },
  { value: 'BANNED_WORD_UPDATE', label: '금칙어 수정', tone: 'primary' },
  { value: 'BANNED_WORD_DELETE', label: '금칙어 삭제', tone: 'muted' },
]

export const actionOf = (value) =>
  ADMIN_ACTION_TYPES.find((item) => item.value === value) ?? { value, label: value, tone: 'muted' }

/** 활동 로그 대상으로 가는 관리자 화면 링크 (없으면 null). 삭제된 대상은 열면 404 안내가 나온다. */
export function auditTargetLink(log) {
  const detail = log.detail ?? {}
  switch (log.targetType) {
    case 'MEMBER':
      return { name: 'admin-members', query: { detail: log.targetId } }
    case 'BOARD':
      return { name: 'admin-boards', query: { detail: log.targetId } }
    case 'COMMENT':
      return detail.boardId ? { name: 'admin-boards', query: { detail: detail.boardId } } : null
    case 'PROBLEM':
      return { name: 'admin-problems', query: { detail: log.targetId } }
    case 'PROBLEM_REPORT':
      return detail.problemId
        ? { name: 'admin-problems', query: { tab: 'reports', detail: detail.problemId } }
        : null
    case 'CHALLENGE':
      return log.actionType === 'CHALLENGE_DELETE'
        ? null
        : { name: 'admin-challenges', query: { detail: log.targetId } }
    case 'SITE_NOTICE':
      return { name: 'admin-operations', query: { tab: 'notices' } }
    case 'BANNED_WORD':
      return { name: 'admin-operations', query: { tab: 'words' } }
    default:
      return null
  }
}

/** 활동 로그 detail 을 한 줄 요약으로 (사유 · 바뀐 칸 · 처리 결과) */
const FIELD_LABELS = {
  questionText: '본문',
  choices: '보기',
  answer: '정답',
  solution: '해설',
  message: '문구',
  level: '종류',
  startsAt: '시작',
  endsAt: '종료',
}
export function auditSummary(log) {
  const d = log.detail ?? {}
  const parts = []
  if (d.title) parts.push(`「${d.title}」`)
  if (d.problemCode) parts.push(d.problemCode)
  if (d.changedFields)
    parts.push(`${d.changedFields.map((f) => FIELD_LABELS[f] ?? f).join(' · ')} 수정`)
  if (d.answer) parts.push(`정답 ${d.answer.before} → ${d.answer.after}`)
  if (d.handledCount) parts.push(`신고 ${d.handledCount}건`)
  if (d.hidden) parts.push('숨김')
  if (d.restored) parts.push('숨김 해제')
  if (d.suspended) parts.push('작성자 정지')
  if (d.targetDeleted) parts.push('대상 삭제됨')
  if (d.reason) parts.push(`사유: ${d.reason}`)
  if (d.previousReason) parts.push(`이전 정지 사유: ${d.previousReason}`)
  if (d.suspendReason) parts.push(`정지 사유: ${d.suspendReason}`)
  if (d.message) parts.push(`「${d.message}」`)
  if (d.previousWord) parts.push(`${d.previousWord} → ${d.word}`)
  else if (d.word) parts.push(`「${d.word}」`)
  if (d.previousEndDate) parts.push(`종료일 ${d.previousEndDate} → ${d.endDate}`)
  if (d.participants !== undefined) parts.push(`참여 기록 ${d.participants}건 함께 삭제`)
  return parts.join(' · ')
}

/* ───── 챌린지 · 결제 · 운영 도구 ───── */
export const CHALLENGE_PHASES = [
  { value: 'ongoing', label: '진행 중', tone: 'success' },
  { value: 'upcoming', label: '시작 전', tone: 'primary' },
  { value: 'ended', label: '종료', tone: 'muted' },
]

export const PAYMENT_STATUSES = [
  { value: 'DONE', label: '결제 완료', tone: 'success' },
  { value: 'READY', label: '결제 대기', tone: 'muted' },
  { value: 'CANCELED', label: '취소', tone: 'warn' },
  { value: 'FAILED', label: '실패', tone: 'danger' },
]

/** 백엔드 PaymentPlan 과 같은 코드 · 이름 */
export const PAYMENT_PLANS = [
  { value: 'PASS_7D', label: '시험기간 7일 벼락치기 패스' },
  { value: 'PRO_30D', label: 'Re:Solve Pro 30일 패스' },
  { value: 'PRO_90D', label: '한 학기(90일) 올인원 패스' },
  { value: 'CREDIT_15', label: 'AI 정밀 첨삭 15크레딧' },
  { value: 'CREDIT_50', label: 'AI 정밀 첨삭 50+5크레딧' },
]

export const SITE_NOTICE_LEVELS = [
  { value: 'INFO', label: '안내', tone: 'primary' },
  { value: 'WARNING', label: '주의', tone: 'warn' },
]

export const SITE_NOTICE_PHASES = [
  { value: 'ACTIVE', label: '노출 중', tone: 'success' },
  { value: 'SCHEDULED', label: '예약', tone: 'primary' },
  { value: 'ENDED', label: '종료', tone: 'muted' },
]

export const toneOf = (list, value) => list.find((item) => item.value === value)?.tone ?? 'muted'

export const formatWon = (value) => `${(value ?? 0).toLocaleString()}원`
