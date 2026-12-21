package com.ssafy.resolve.domain.admin.dto;

import java.util.List;

/**
 * 문제 품질 지표 (F1327).
 * lowAccuracy: 제출 minAttempts 회 이상이면서 정답률 maxCorrectRate% 미만인 문제 (정답률 낮은 순)
 * mostReported: 오류 신고가 많은 문제 (전체 신고 수 많은 순)
 */
public record AdminProblemQualityResponse(
        int minAttempts,
        int maxCorrectRate,
        List<AdminProblemSummaryResponse> lowAccuracy,
        List<AdminProblemSummaryResponse> mostReported
) {
}
