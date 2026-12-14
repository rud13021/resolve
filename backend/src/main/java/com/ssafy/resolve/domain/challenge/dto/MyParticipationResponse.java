package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 상세의 내 참여 (설계 §4-4).
 * rank: 랭킹 순위 (DROPPED 면 null). activityDates: 원장에 인정된 활동 날짜(출석 캘린더, 레거시 행은 날짜가 없어 빠진다).
 * tier: 현재 등급, tierHistory: 등급 도달 기록 (낮은 단계부터, §14-3).
 * countedToday: 오늘 인정된 단위 수. legacyCount: 날짜 없는 레거시 원장(L:n, 006 이관분) 수 → 화면 "이전 기록 n개" (기본 0).
 */
public record MyParticipationResponse(
        Long participantId,
        String status,
        String displayStatus,
        int currentCount,
        int targetCount,
        BigDecimal progressRate,
        LocalDateTime joinedAt,
        LocalDateTime countingSince,
        LocalDateTime completedAt,
        Integer rank,
        List<LocalDate> activityDates,
        int countedToday,
        int legacyCount,
        String tier,
        List<TierReachResponse> tierHistory
) {
}
