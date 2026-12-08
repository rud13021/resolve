package com.ssafy.resolve.domain.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record AiWeeklyReportRequest(
        @Min(value = 1, message = "분석 기간은 최소 1일 이상이어야 합니다.")
        @Max(value = 30, message = "분석 기간은 최대 30일 이하로 입력해 주세요.")
        Integer days
) {
    public int resolvedDays() {
        return days != null ? days : 7;
    }
}