package com.ssafy.resolve.domain.dashboard.dto;

public record DashboardSummaryResponse(
        int totalSolvedCount,
        int totalCorrectCount,
        double overallAccuracyRate,
        int todaySolvedCount,
        int dailyGoalCount,
        double dailyGoalRate,
        int streakDays,
        int unresolvedWrongCount,
        int resolvedWrongCount,
        Double avgVisionPartialScore,
        int visionGradingCount
) {
}