package com.ssafy.resolve.domain.dashboard.dto;

public record CategoryBalanceResponse(
        String category,
        int solvedCount,
        int correctCount,
        double accuracyRate,
        Double avgPartialScore,
        int visionCount,
        String diagnosisTag
) {
}