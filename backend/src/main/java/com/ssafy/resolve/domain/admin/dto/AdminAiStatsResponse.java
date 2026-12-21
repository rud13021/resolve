package com.ssafy.resolve.domain.admin.dto;

import java.util.List;

/**
 * AI 모니터링 통계 (F1328). 최근 days 일(오늘 포함) ai_call_log 집계. 개별 회원 · 요청 내용은 담지 않는다.
 * - overall 은 전체 유형 합계 (callType = "ALL"), byType 은 RAG_TUTOR · VISION_GRADING · WEEKLY_REPORT 순서로 항상 셋
 * - providers 는 성공한 호출의 모델 비율 (많은 순)
 */
public record AdminAiStatsResponse(
        int days,
        AdminAiTypeStat overall,
        List<AdminAiTypeStat> byType,
        List<AdminAiProviderStat> providers,
        List<AdminAiDailyStat> daily
) {
}
