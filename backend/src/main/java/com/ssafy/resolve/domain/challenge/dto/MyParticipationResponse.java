package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 상세의 내 참여 (설계 §4-4).
 * rank: 랭킹 순위 (DROPPED 면 null). activityDates: 원장에 인정된 활동 날짜(출석 캘린더, 레거시 행은 날짜가 없어 빠진다).
 * tier: 현재 등급, tierHistory: 등급 도달 기록 (낮은 단계부터, §14-3).
 * 연속형(STREAK_SOLVE)만 (§14-4, 다른 유형은 null): currentStreak 현재 연속 일수, bestStreak 최장 연속(= currentCount 상한 전),
 * streakAlive 진행 중이고 오늘 또는 어제까지 이어짐.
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
        List<TierReachResponse> tierHistory,
        Integer currentStreak,
        Integer bestStreak,
        Boolean streakAlive
) {
}
