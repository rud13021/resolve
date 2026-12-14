package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDateTime;

/** 완주 훅(ChallengeRewardPolicy)에 넘기는 정보 */
public record ChallengeCompletion(
        Long participantId,
        Long challengeId,
        Long memberId,
        boolean official,
        LocalDateTime completedAt
) {
}
