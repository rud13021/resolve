package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PATCH /progress (재동기화) 결과. 요청 본문은 읽지 않고 서버 기록으로 다시 계산한다.
 * addedCount: 이번 호출로 새로 인정된 단위 수, newlyCompleted: 이번 호출로 완주했으면 true
 * tier: 현재 등급, newTier: 이번 호출로 처음 닿은 가장 높은 등급 (§14-3)
 */
public record ChallengeProgressResponse(
        Long challengeId,
        int currentCount,
        int targetCount,
        BigDecimal progressRate,
        String status,
        String displayStatus,
        LocalDateTime completedAt,
        int addedCount,
        boolean newlyCompleted,
        String tier,
        String newTier
) {
}
