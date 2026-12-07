package com.ssafy.resolve.domain.dashboard.dto;

import java.time.LocalDate;

public record DailyTrendResponse(
        LocalDate studyDate,
        int solvedCount,
        int correctCount
) {
}