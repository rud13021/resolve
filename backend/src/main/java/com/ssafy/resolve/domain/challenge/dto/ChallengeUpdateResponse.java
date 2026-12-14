package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;

/** 문제 제출 · 쌍둥이 극복 응답에 붙는 챌린지 반영 결과 1건 (설계 §5-6). 이번 요청으로 +1 된 챌린지만 담는다. */
public record ChallengeUpdateResponse(
        Long challengeId,
        String title,
        String goalType,
        int currentCount,
        int targetCount,
        BigDecimal progressRate,
        boolean newlyCompleted
) {
}
