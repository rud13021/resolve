import http from './http'

/** F1307 내 프로필 조회 */
export const getMe = () => http.get('/api/members/me')

/** F1308 내 정보 수정 (보낸 필드만 수정, 비밀번호 변경 시 currentPassword + newPassword) */
export const updateMe = (payload) => http.put('/api/members/me', payload)

/** 아이디 설정 (아이디 없는 회원이 한 번만) → 수정된 회원 정보 */
export const setLoginId = (loginId) => http.put('/api/members/me/login-id', { loginId })

/**
 * F1309 회원 탈퇴. DELETE 에 본문을 실어야 해서 axios 의 { data } 를 쓴다.
 * @param {string} [currentPassword] 이메일 가입 회원의 현재 비밀번호 (Google 가입 회원은 생략 → 본문 없이 보낸다)
 *   비었으면 400 CURRENT_PASSWORD_REQUIRED, 틀리면 400 PASSWORD_MISMATCH (모두 data.field = currentPassword)
 */
export const withdraw = (currentPassword) =>
  http.delete('/api/members/me', currentPassword === undefined ? {} : { data: { currentPassword } })

/**
 * 내가 쓴 글 (최신순, 관리자가 숨긴 글 포함)
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', page?: number, size?: number }} params size 최대 100
 * @returns PageResponse — content[]: getBoards 항목과 같은 필드 + hidden (true 면 관리자가 숨긴 글, 상세는 404)
 */
export const getMyBoards = (params) => http.get('/api/members/me/boards', { params })

/**
 * 내가 쓴 댓글 (최신순, 숨긴 댓글 · 숨긴 글의 댓글 포함)
 * @param {{ page?: number, size?: number }} params size 최대 100
 * @returns PageResponse — content[]: { commentId, content, hidden, createdAt, boardId, boardTitle, boardHidden }
 *   hidden: content 가 원문 대신 안내 문구 · boardHidden: 원글이 숨겨져 boardId · boardTitle 이 null
 */
export const getMyComments = (params) => http.get('/api/members/me/comments', { params })

/**
 * 내 활동 수 → { boardCount, commentCount, receivedLikeCount, likedBoardCount }
 * boardCount · commentCount 는 내 글 · 댓글 목록의 totalElements 와 같다 (숨긴 것 포함)
 * likedBoardCount 는 좋아요한 글 목록(getMyLikedBoards)의 totalElements 와 같다 (숨긴 글 제외)
 */
export const getMyActivitySummary = () => http.get('/api/members/me/activity-summary')

/** 회원 공개 프로필 (팔로우 수 · 내가 팔로우 중인지 포함, 로그인 없이도 조회 가능) */
export const getMember = (memberId) => http.get(`/api/members/${memberId}`)

/**
 * 회원 검색 (닉네임 부분 일치, 로그인 없이도 가능). 탈퇴 · 정지 회원은 나오지 않는다.
 * @param {{ keyword: string, page?: number, size?: number }} params keyword 는 2자 이상 (아니면 400, field = keyword)
 * @returns PageResponse<{ memberId, nickname, schoolLevel, grade, followerCount, followedByMe, followsMe }>
 *   followedByMe · followsMe 는 로그인한 나 기준 (비로그인 · 본인이면 false)
 */
export const searchMembers = (params) => http.get('/api/members/search', { params })
