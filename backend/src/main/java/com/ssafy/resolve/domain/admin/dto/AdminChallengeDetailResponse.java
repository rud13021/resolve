package com.ssafy.resolve.domain.admin.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** 관리자 챌린지 상세: 목록 칸 + 설명 · 하루 기준 · 정원 · 이미지 (응답에서는 한 단계로 펼친다) */
public record AdminChallengeDetailResponse(
        @JsonUnwrapped AdminChallengeSummaryResponse summary,
        String description,
        Integer dailyMin,
        Integer maxParticipants,
        String imageUrl
) {
}
