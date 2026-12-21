package com.ssafy.resolve.domain.admin.dto;

/**
 * 관리자 문제 목록 · 품질 지표의 문제 1개 (F1320, F1327).
 * attemptCount: 제출 수 (study_log_detail 기준, 같은 회원이 여러 번 풀면 모두 센다), correctRate: 정답률(%, 소수 첫째 자리, 제출이 없으면 null)
 * pendingReportCount · reportCount: 처리 중 · 전체 오류 신고 수
 */
public record AdminProblemSummaryResponse(
        Long problemId,
        String problemCode,
        String school,
        String grade,
        String category,
        String problemType,
        String difficulty,
        Integer conceptId,
        String conceptName,
        boolean active,
        long attemptCount,
        Double correctRate,
        long pendingReportCount,
        long reportCount
) {
}
