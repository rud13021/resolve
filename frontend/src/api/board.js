import http from './http'

/**
 * F1314 게시글 목록
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', problemId?: number, keyword?: string, page?: number, size?: number }} params
 * @returns PageResponse { content, page, size, totalElements, totalPages, hasNext }
 */
export const getBoards = (params) => http.get('/api/boards', { params })

/** F1314 게시글 상세 (조회수 +1, problem · comments 포함) */
export const getBoard = (boardId) => http.get(`/api/boards/${boardId}`)

/** F1314 게시글 작성 → { boardId } */
export const createBoard = (payload) => http.post('/api/boards', payload)

/** F1314 게시글 수정 (모든 필드를 보낸다) */
export const updateBoard = (boardId, payload) => http.put(`/api/boards/${boardId}`, payload)

/** F1314 게시글 삭제 */
export const deleteBoard = (boardId) => http.delete(`/api/boards/${boardId}`)

/** F1315 댓글 목록 */
export const getComments = (boardId) => http.get(`/api/boards/${boardId}/comments`)

/** F1315 댓글 작성 → 작성된 댓글 */
export const createComment = (boardId, content) =>
  http.post(`/api/boards/${boardId}/comments`, { content })

/** F1315 댓글 수정 → 수정된 댓글 */
export const updateComment = (commentId, content) =>
  http.put(`/api/comments/${commentId}`, { content })

/** F1315 댓글 삭제 */
export const deleteComment = (commentId) => http.delete(`/api/comments/${commentId}`)
