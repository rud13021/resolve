import http from './http'

/** F1311 팔로우 */
export const follow = (targetId) => http.post(`/api/members/${targetId}/follow`)

/** F1311 팔로우 취소 */
export const unfollow = (targetId) => http.delete(`/api/members/${targetId}/follow`)

/** F1311 팔로워 삭제 — 나를 팔로우한 회원을 내 팔로워에서 뺀다. 관계가 없으면 404 */
export const removeFollower = (followerId) => http.delete(`/api/members/me/followers/${followerId}`)

/**
 * F1311 내 팔로잉 / 팔로워 목록 (최근 팔로우 순)
 * @param {'following' | 'follower'} type
 * @param {{ keyword?: string, page?: number, size?: number }} [paging]
 *   keyword: 닉네임 부분 일치 검색 (생략하면 전체). page 는 0부터, size 는 기본 20 · 최대 100
 * @returns {{ type, followingCount, followerCount,
 *   members: PageResponse<{ memberId, nickname, schoolLevel, grade, followedByMe, followsMe, followedAt }> }}
 *   PageResponse = { content, page, size, totalElements, totalPages, hasNext }
 *   followingCount · followerCount 는 검색과 상관없는 전체 수, members.totalElements 는 검색 결과 수
 *   followsMe: 그 회원이 나를 팔로우 중인지 (followedByMe 와 함께 true 면 맞팔로우)
 */
export const getMyFollows = (type = 'following', paging = {}) =>
  http.get('/api/members/me/follows', { params: { type, ...paging } })

/**
 * F1311 다른 회원의 팔로잉 / 팔로워 목록 (로그인하지 않아도 볼 수 있다)
 * followedByMe · followsMe 는 로그인한 나 기준이다. (비로그인이면 false)
 * @param {number} memberId 목록을 볼 회원
 * @param {'following' | 'follower'} type
 * @param {{ keyword?: string, page?: number, size?: number }} [paging]
 * @returns getMyFollows 와 같은 형태. 탈퇴했거나 없는 회원이면 404
 */
export const getMemberFollows = (memberId, type = 'following', paging = {}) =>
  http.get(`/api/members/${memberId}/follows`, { params: { type, ...paging } })
