package com.ssafy.resolve.domain.study.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record StudyLogDetailResponse(
        Long logId,
        LocalDate studyDate,
        String title,
        String memo,
        int solvedCount,
        int correctCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<StudyDetailItemResponse> details
) {
}