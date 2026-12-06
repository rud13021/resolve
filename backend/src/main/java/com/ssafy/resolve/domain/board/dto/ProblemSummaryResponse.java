package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글에 태그된 문제 요약. questionText 에는 LaTeX · HTML table 이 포함될 수 있다.
 */
public record ProblemSummaryResponse(
        Long problemId,
        String school,
        String grade,
        String category,
        String problemType,
        String difficulty,
        String conceptName,
        String questionText
) {
}
