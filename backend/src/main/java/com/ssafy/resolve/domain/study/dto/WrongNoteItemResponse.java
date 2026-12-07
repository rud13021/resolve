package com.ssafy.resolve.domain.study.dto;

import java.time.LocalDateTime;

public record WrongNoteItemResponse(
        Long detailId,
        Long logId,
        Long problemId,
        String problemCode,
        String school,
        String grade,
        String category,
        String problemType,
        String difficulty,
        Integer conceptId,
        String conceptName,
        String questionText,
        String submittedAnswer,
        String correctAnswer,
        boolean resolved,
        String wrongReason,
        String wrongMemo,
        Integer solvedSeconds,
        LocalDateTime solvedAt,
        int coachingCount,
        Integer latestPartialScore
) {
}