package com.ssafy.resolve.domain.admin.dto;

/**
 * AI 호출 유형별 집계 (F1328). failureRate 는 % (소수 첫째 자리), 호출이 없으면 null.
 * 응답 시간(ms)은 실패한 호출도 포함한다. p95 는 nearest-rank 방식 (95% 이상이 그 값 이하).
 */
public record AdminAiTypeStat(
        String callType,
        long calls,
        long failures,
        Double failureRate,
        Long avgLatencyMs,
        Long p95LatencyMs
) {
}
