package com.ssafy.resolve.domain.study.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record StudyLogSummaryResponse(
        Long logId,
        LocalDate studyDate,
        String title,
        String memo,
        int solvedCount,
        int correctCount,
        LocalDateTime createdAt
) {
}