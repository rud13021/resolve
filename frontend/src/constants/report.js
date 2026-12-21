/** 신고 사유 · 상태 (서버 ReportReasonType · ReportStatus 와 같은 값) */
export const REPORT_REASONS = [
  { value: 'ABUSE', label: '욕설 · 비방' },
  { value: 'SPAM', label: '광고 · 스팸' },
  { value: 'FLOOD', label: '도배' },
  { value: 'INAPPROPRIATE', label: '부적절한 내용' },
  { value: 'ETC', label: '기타' },
]

export const REPORT_STATUSES = [
  { value: 'PENDING', label: '대기' },
  { value: 'RESOLVED', label: '처리 완료' },
  { value: 'REJECTED', label: '반려' },
]

export const REPORT_TARGET_TYPES = [
  { value: 'BOARD', label: '게시글' },
  { value: 'COMMENT', label: '댓글' },
]

export const REPORT_DETAIL_MAX = 200
export const PROBLEM_REPORT_REASON_MAX = 500
