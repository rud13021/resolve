import http from './http'

/** F1307 내 프로필 조회 */
export const getMe = () => http.get('/api/members/me')

/** F1308 내 정보 수정 (보낸 필드만 수정, 비밀번호 변경 시 currentPassword + newPassword) */
export const updateMe = (payload) => http.put('/api/members/me', payload)

/** 아이디 설정 (아이디 없는 회원이 한 번만) → 수정된 회원 정보 */
export const setLoginId = (loginId) => http.put('/api/members/me/login-id', { loginId })

/** F1309 회원 탈퇴 */
export const withdraw = () => http.delete('/api/members/me')

/** 회원 공개 프로필 (팔로우 수 · 내가 팔로우 중인지 포함, 로그인 없이도 조회 가능) */
export const getMember = (memberId) => http.get(`/api/members/${memberId}`)

/**
 * 회원 검색 (닉네임 부분 일치, 로그인 없이도 가능). 탈퇴 · 정지 회원은 나오지 않는다.
 * @param {{ keyword: string, page?: number, size?: number }} params keyword 는 2자 이상 (아니면 400, field = keyword)
 * @returns PageResponse<{ memberId, nickname, schoolLevel, grade, followerCount, followedByMe, followsMe }>
 *   followedByMe · followsMe 는 로그인한 나 기준 (비로그인 · 본인이면 false)
 */
export const searchMembers = (params) => http.get('/api/members/search', { params })
