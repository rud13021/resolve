package com.ssafy.resolve.domain.challenge.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 챌린지 상세 = 목록 필드 + 설명 · 개설 시각 · 내 참여 · 랭킹 (상위 50명) (설계 §4-4) */
public record ChallengeDetailResponse(
        Long challengeId,
        String title,
        String category,
        String goalType,
        int targetCount,
        Integer dailyMin,
        String imageUrl,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        long daysLeft,
        boolean official,
        WriterResponse creator,
        int participantCount,
        Integer maxParticipants,
        String description,
        LocalDateTime createdAt,
        boolean createdByMe,
        MyParticipationResponse myParticipation,
        List<RankingItemResponse> ranking,
        List<ChallengeTier.Threshold> tierThresholds
) {
}
