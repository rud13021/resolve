import http from './http'

/**
 * F1314 게시글 목록
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', problemId?: number, keyword?: string,
 *   following?: boolean, page?: number, size?: number }} params
 *   following: true 면 내가 팔로우한 회원의 글만 (로그인 필요, 비로그인이면 401). 다른 조건과 함께 쓸 수 있다.
 * @returns PageResponse { content, page, size, totalElements, totalPages, hasNext }
 */
export const getBoards = (params) => http.get('/api/boards', { params })

/**
 * F1314 게시글 상세 (조회수 +1, problem · comments 포함)
 * @returns { boardId, boardType, title, content, writer: { memberId, nickname, withdrawn },
 *   writerFollowedByMe, viewCount, createdAt, updatedAt, problem, comments }
 *   writerFollowedByMe: 내가 작성자를 팔로우 중인지 (비로그인 · 내 글 · 탈퇴한 작성자면 false)
 */
export const getBoard = (boardId) => http.get(`/api/boards/${boardId}`)

/** F1314 게시글 작성 → { boardId } */
export const createBoard = (payload) => http.post('/api/boards', payload)

/** F1314 게시글 수정 (모든 필드를 보낸다) */
export const updateBoard = (boardId, payload) => http.put(`/api/boards/${boardId}`, payload)

/** F1314 게시글 삭제 */
export const deleteBoard = (boardId) => http.delete(`/api/boards/${boardId}`)

/**
 * F1315 댓글 목록 (작성 순)
 * @returns [{ commentId, boardId, content, writer: { memberId, nickname, withdrawn },
 *   writerFollowedByMe, createdAt, updatedAt, hidden }]
 *   writerFollowedByMe: 내가 댓글 작성자를 팔로우 중인지 (비로그인 · 내 댓글 · 탈퇴한 작성자면 false)
 */
export const getComments = (boardId) => http.get(`/api/boards/${boardId}/comments`)

/** F1315 댓글 작성 → 작성된 댓글 */
export const createComment = (boardId, content) =>
  http.post(`/api/boards/${boardId}/comments`, { content })

/** F1315 댓글 수정 → 수정된 댓글 */
export const updateComment = (commentId, content) =>
  http.put(`/api/comments/${commentId}`, { content })

/** F1315 댓글 삭제 */
export const deleteComment = (commentId) => http.delete(`/api/comments/${commentId}`)
