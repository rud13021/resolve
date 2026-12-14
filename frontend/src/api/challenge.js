import http from './http'

/**
 * 응답 모양 (docs/challenge_design.md §4-4)
 * ChallengeSummary = { challengeId, title, category, goalType, targetCount, dailyMin, imageUrl,
 *   startDate, endDate, status: 'ongoing'|'upcoming'|'ended', daysLeft, official,
 *   creator: { memberId, nickname, withdrawn }, participantCount, maxParticipants,
 *   myParticipation: null | { status, displayStatus, currentCount, progressRate } }
 * status(저장) = IN_PROGRESS | COMPLETED | DROPPED, displayStatus = 저장 상태 + FAILED(끝났는데 IN_PROGRESS)
 */

/**
 * F1312 챌린지 목록 (공식 챌린지가 먼저)
 * @param {{ status?: 'ongoing'|'upcoming'|'ended', category?: string,
 *   goalType?: 'SOLVE_COUNT'|'CORRECT_COUNT'|'STUDY_DAYS'|'WRONG_RESOLVE'|'STREAK_SOLVE',
 *   joined?: boolean, myStatus?: 'IN_PROGRESS'|'COMPLETED'|'DROPPED', page?: number, size?: number }} params
 *   joined: true 면 내가 참여한 챌린지만 (로그인 필요, 비로그인이면 401). status 를 생략하면 단계와 상관없이
 * @returns PageResponse<ChallengeSummary> { content, page, size, totalElements, totalPages, hasNext }
 */
export const getChallenges = (params) => http.get('/api/challenges', { params })

/**
 * F1312 챌린지 상세 = ChallengeSummary +
 *   { description, createdAt, createdByMe,
 *     myParticipation: null | { participantId, status, displayStatus, currentCount, targetCount, progressRate,
 *       joinedAt, countingSince, completedAt, rank, activityDates: ['2026-12-10', ...], countedToday, legacyCount },
 *     ranking: [{ rank, member: { memberId, nickname, withdrawn }, currentCount, progressRate, status,
 *       displayStatus, completedAt, followedByMe, followsMe }] }  (상위 50명, 취소 · 탈퇴 회원 제외)
 *   legacyCount: 날짜 없는 이전 기록 수 ("이전 기록 n개")
 */
export const getChallenge = (challengeId) => http.get(`/api/challenges/${challengeId}`)

/**
 * F1312 챌린지 개설 → 201 { challengeId }. 개설자는 자동으로 참여한다.
 * @param {{ title, description?, category?, targetCount, imageUrl?, startDate, endDate,
 *   goalType?, dailyMin?, maxParticipants? }} payload  (goalType 생략 시 SOLVE_COUNT)
 */
export const createChallenge = (payload) => http.post('/api/challenges', payload)

/** F1312 챌린지 삭제 (개설자만). 다른 참여자의 기록이 있으면 409 + data.code = CHALLENGE_HAS_CONTRIBUTIONS */
export const deleteChallenge = (challengeId) => http.delete(`/api/challenges/${challengeId}`)

/** F1313 참여 · 재참여 → { participantId, status, currentCount, progressRate, rejoined } */
export const joinChallenge = (challengeId) => http.post(`/api/challenges/${challengeId}/join`)

/**
 * F1313 진행도 새로고침. 본문 없이 보내면 서버가 내 풀이 기록으로 다시 계산한다(여러 번 불러도 결과가 같다).
 * @returns { challengeId, currentCount, targetCount, progressRate, status, displayStatus, completedAt,
 *   addedCount, newlyCompleted, tier, newTier }  — 참여하지 않았으면 404, 취소했으면 409
 */
export const syncChallengeProgress = (challengeId) =>
  http.patch(`/api/challenges/${challengeId}/progress`)

/** F1313 참여 취소 → { status: 'DROPPED', currentCount, progressRate }. 진행도는 남는다. */
export const leaveChallenge = (challengeId) => http.delete(`/api/challenges/${challengeId}/leave`)
