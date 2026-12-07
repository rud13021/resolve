package com.ssafy.resolve.domain.problem.dto;

public record ProblemDetailResponse(
        Long problemId,
        String problemCode,
        String school,
        String grade,
        String semester,
        String category,
        String problemType,
        String difficulty,
        String achievementStandard,
        String questionText,
        String choices,
        String answer,
        String solution,
        Integer conceptId,
        String conceptName,
        String conceptSemester
) {
    public ProblemDetailResponse withoutAnswer() {
        return new ProblemDetailResponse(
                problemId, problemCode, school, grade, semester, category,
                problemType, difficulty, achievementStandard, questionText, choices,
                null, null, conceptId, conceptName, conceptSemester
        );
    }
}