import http from './http'

/**
 * 관리자 API (ROLE_ADMIN 전용. 서버의 SecurityConfig 가 /api/admin/** 를 막는다)
 * 이번 범위는 게시글 · 댓글 관리만. 회원 관리(/api/admin/members)는 아직 화면이 없다.
 */

/**
 * F1319 게시글 목록 (숨긴 글 포함, 최신순)
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', hidden?: boolean, memberId?: number, keyword?: string, page?: number, size?: number }} params
 * @returns PageResponse<{ boardId, boardType, title, writer, viewCount, commentCount, hidden, notice, createdAt }>
 */
export const getAdminBoards = (params) => http.get('/api/admin/boards', { params })

/** F1319 게시글 숨김 / 숨김 해제 → { boardId, hidden } */
export const setBoardHidden = (boardId, hidden) =>
  http.patch(`/api/admin/boards/${boardId}/hidden`, { hidden })

/** F1319 게시글 강제 삭제 (댓글 포함, 복구 불가) */
export const deleteBoardByAdmin = (boardId) => http.delete(`/api/admin/boards/${boardId}`)

/** F1319 댓글 숨김 / 숨김 해제 → { commentId, hidden } */
export const setCommentHidden = (commentId, hidden) =>
  http.patch(`/api/admin/comments/${commentId}/hidden`, { hidden })

/** F1319 댓글 강제 삭제 (복구 불가) */
export const deleteCommentByAdmin = (commentId) => http.delete(`/api/admin/comments/${commentId}`)
