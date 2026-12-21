package com.ssafy.resolve.domain.admin.dto;

/**
 * 관리자 문제 상세 (F1320). 비활성 문제도 조회된다. questionText · choices · solution 은 원문(LaTeX · HTML) 그대로다.
 * attemptCount · correctCount: 제출 수 · 정답 제출 수
 */
public record AdminProblemDetailResponse(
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
        boolean active,
        long attemptCount,
        long correctCount,
        long pendingReportCount
) {
}
