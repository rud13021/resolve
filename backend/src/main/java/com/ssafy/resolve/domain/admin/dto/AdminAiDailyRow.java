package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/** ai_call_log 날짜별 집계 행 (호출이 있는 날만) */
public record AdminAiDailyRow(
        LocalDate date,
        long calls,
        long failures
) {
}
