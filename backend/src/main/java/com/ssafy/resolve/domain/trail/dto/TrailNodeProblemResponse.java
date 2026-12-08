package com.ssafy.resolve.domain.trail.dto;

public record TrailNodeProblemResponse(
        Long problemId,
        String problemCode,
        String school,
        String grade,
        String semester,
        String category,
        String problemType,
        String difficulty,
        Integer conceptId,
        String conceptName,
        String questionText,
        boolean solved,
        boolean everCorrect,
        int attemptCount
) {
}