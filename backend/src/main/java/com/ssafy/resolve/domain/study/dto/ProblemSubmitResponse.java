package com.ssafy.resolve.domain.study.dto;

public record ProblemSubmitResponse(
        Long detailId,
        Long logId,
        Long problemId,
        String submittedAnswer,
        String correctAnswer,
        boolean correct,
        boolean wrongNote,
        String solution,
        Integer conceptId,
        String conceptName
) {
}