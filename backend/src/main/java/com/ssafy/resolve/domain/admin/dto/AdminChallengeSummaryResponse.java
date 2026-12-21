package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 관리자 챌린지 목록 1행. phase 는 공개 API 와 같은 소문자(ongoing / upcoming / ended).
 * participantCount = 진행 중 + 완주 (참여 취소 제외), completionRate = 완주 / participantCount (%, 참여자가 없으면 null)
 */
public record AdminChallengeSummaryResponse(
        Long challengeId,
        String title,
        Long creatorId,
        String creatorNickname,
        boolean official,
        String goalType,
        String category,
        int targetCount,
        LocalDate startDate,
        LocalDate endDate,
        String phase,
        long inProgressCount,
        long completedCount,
        long droppedCount,
        long participantCount,
        Double completionRate,
        LocalDateTime createdAt
) {
}
