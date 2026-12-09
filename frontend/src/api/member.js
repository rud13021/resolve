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
