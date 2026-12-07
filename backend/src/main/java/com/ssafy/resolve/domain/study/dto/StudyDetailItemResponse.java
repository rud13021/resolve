package com.ssafy.resolve.domain.study.dto;

import java.time.LocalDateTime;

public record StudyDetailItemResponse(
        Long detailId,
        Long problemId,
        String school,
        String grade,
        String category,
        String difficulty,
        Integer conceptId,
        String conceptName,
        String questionText,
        String submittedAnswer,
        String correctAnswer,
        boolean correct,
        boolean wrongNote,
        boolean resolved,
        String wrongReason,
        String wrongMemo,
        Integer solvedSeconds,
        LocalDateTime solvedAt
) {
}