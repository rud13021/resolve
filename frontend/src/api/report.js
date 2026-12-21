import http from './http'

/** 신고 API (로그인 필요). 처리는 관리자 화면(api/admin.js)에서 한다. */

/**
 * 게시글 · 댓글 신고 (F1323) → { reportId }
 * 내 글 · 댓글은 400, 이미 신고한 대상은 409
 * @param {{ targetType: 'BOARD'|'COMMENT', targetId: number, reasonType: 'ABUSE'|'SPAM'|'FLOOD'|'INAPPROPRIATE'|'ETC', reasonDetail?: string }} payload
 */
export const reportContent = (payload) => http.post('/api/reports', payload)

/** 문제 오류 신고 (F1325) → { problemReportId }. 같은 문제에 처리 중인 내 신고가 있으면 409 */
export const reportProblem = (problemId, reason) =>
  http.post(`/api/problems/${problemId}/reports`, { reason })
