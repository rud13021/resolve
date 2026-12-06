import http from './http'

/** F1311 팔로우 */
export const follow = (targetId) => http.post(`/api/members/${targetId}/follow`)

/** F1311 팔로우 취소 */
export const unfollow = (targetId) => http.delete(`/api/members/${targetId}/follow`)

/**
 * F1311 내 팔로잉 / 팔로워 목록
 * @param {'following' | 'follower'} type
 * @returns {{ type, followingCount, followerCount, members: [{ memberId, nickname, schoolLevel, grade, followedByMe, followedAt }] }}
 */
export const getMyFollows = (type = 'following') =>
  http.get('/api/members/me/follows', { params: { type } })
