package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDateTime;

/** 등급 훅(ChallengeRewardPolicy.onTierReached)에 넘기는 정보. 단계마다 정확히 1번 */
public record ChallengeTierReached(
        Long participantId,
        Long challengeId,
        Long memberId,
        boolean official,
        String tier,
        LocalDateTime reachedAt
) {
}
