package com.ssafy.resolve.domain.problem.dto;

public record ProblemSearchCondition(
        String school,
        String grade,
        String category,
        String difficulty,
        String problemType,
        Integer conceptId,
        String keyword,
        int size,
        int offset
) {
}