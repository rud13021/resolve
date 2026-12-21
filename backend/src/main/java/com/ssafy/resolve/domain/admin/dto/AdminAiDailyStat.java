package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/** AI 호출 일별 추이 (F1328). 호출이 없는 날도 0 으로 채운다. */
public record AdminAiDailyStat(
        LocalDate date,
        long calls,
        long failures
) {
}
