package com.ssafy.resolve.domain.problem.dto;

import java.util.List;
// 3분 빠른 진단 5문항 세트
public record DiagnosticSetResponse(
        String targetSchool,
        String targetGrade,
        int totalCount,
        List<ProblemDetailResponse> problems
) {
}