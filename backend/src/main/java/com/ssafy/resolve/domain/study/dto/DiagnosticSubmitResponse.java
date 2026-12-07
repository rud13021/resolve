package com.ssafy.resolve.domain.study.dto;

import java.util.List;

public record DiagnosticSubmitResponse(
        Long logId,
        int totalCount,
        int correctCount,
        double accuracyRate,
        String weakestCategory,
        List<CategoryResult> categoryResults,
        List<ProblemSubmitResponse> results
) {
    public record CategoryResult(
            String category,
            int totalCount,
            int correctCount,
            double accuracyRate
    ) {
    }
}