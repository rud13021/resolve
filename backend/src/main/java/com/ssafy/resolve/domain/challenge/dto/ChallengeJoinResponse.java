package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;

/** 참여 · 재참여 결과. rejoined: 취소했던 참여를 되살렸으면 true (진행도는 그대로) */
public record ChallengeJoinResponse(
        Long participantId,
        String status,
        int currentCount,
        BigDecimal progressRate,
        boolean rejoined
) {
}
