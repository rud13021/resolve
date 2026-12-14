package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;

/**
 * 문제 제출 · 쌍둥이 극복 응답에 붙는 챌린지 반영 결과 1건 (설계 §5-6). 이번 요청으로 진행 값이 오른 챌린지만 담는다.
 * tier: 현재 등급 (브론즈 전이면 null), newTier: 이번 요청으로 처음 닿은 가장 높은 등급 (없으면 null) (§14-3)
 */
public record ChallengeUpdateResponse(
        Long challengeId,
        String title,
        String goalType,
        int currentCount,
        int targetCount,
        BigDecimal progressRate,
        boolean newlyCompleted,
        String tier,
        String newTier
) {
}
