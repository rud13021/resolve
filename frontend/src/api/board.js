import http from './http'

/**
 * F1314 게시글 목록
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', problemId?: number, keyword?: string,
 *   following?: boolean, sort?: 'latest'|'likes', page?: number, size?: number }} params
 *   following: true 면 내가 팔로우한 회원의 글만 (로그인 필요, 비로그인이면 401). 다른 조건과 함께 쓸 수 있다.
 *   sort: latest(기본, 최신순) | likes(좋아요 많은 순, 같으면 최신순). 공지는 어느 정렬이든 맨 위. 그 밖의 값은 400
 * @returns PageResponse { content, page, size, totalElements, totalPages, hasNext }
 *   content[]: { boardId, boardType, title, problemId, writer: { memberId, nickname, withdrawn },
 *     viewCount, commentCount, likeCount, createdAt }  likeCount: 탈퇴 회원의 좋아요를 뺀 수
 */
export const getBoards = (params) => http.get('/api/boards', { params })

/**
 * F1314 게시글 상세 (조회수 +1, problem · comments 포함)
 * @returns { boardId, boardType, title, content, writer: { memberId, nickname, withdrawn },
 *   writerFollowedByMe, viewCount, likeCount, likedByMe, createdAt, updatedAt, problem, comments }
 *   writerFollowedByMe: 내가 작성자를 팔로우 중인지 (비로그인 · 내 글 · 탈퇴한 작성자면 false)
 *   likeCount: 탈퇴 회원의 좋아요를 뺀 수 · likedByMe: 내가 좋아요를 눌렀는지 (비로그인이면 false)
 */
export const getBoard = (boardId) => http.get(`/api/boards/${boardId}`)

/** F1314 게시글 작성 → { boardId } */
export const createBoard = (payload) => http.post('/api/boards', payload)

/** F1314 게시글 수정 (모든 필드를 보낸다) */
export const updateBoard = (boardId, payload) => http.put(`/api/boards/${boardId}`, payload)

/** F1314 게시글 삭제 */
export const deleteBoard = (boardId) => http.delete(`/api/boards/${boardId}`)

/**
 * F1314 게시글 좋아요 (로그인 필요, 내 글에도 누를 수 있다)
 * @returns {{ liked: true, likeCount: number }} likeCount: 저장 후 다시 센 값 (탈퇴 회원 제외)
 *   이미 눌렀으면 409 ALREADY_LIKED, 숨긴 글 · 없는 글은 404
 */
export const likeBoard = (boardId) => http.post(`/api/boards/${boardId}/like`)

/**
 * F1314 게시글 좋아요 취소 (로그인 필요)
 * @returns {{ liked: false, likeCount: number }} 누르지 않았으면 404 LIKE_NOT_FOUND
 */
export const unlikeBoard = (boardId) => http.delete(`/api/boards/${boardId}/like`)

/**
 * F1314 내가 좋아요한 글 (로그인 필요, 좋아요한 최근순, 관리자가 숨긴 글 제외)
 * @param {{ page?: number, size?: number }} params
 * @returns PageResponse { content, page, size, totalElements, totalPages, hasNext } — content 는 getBoards 와 같은 형태
 */
export const getMyLikedBoards = (params) => http.get('/api/members/me/likes', { params })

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
