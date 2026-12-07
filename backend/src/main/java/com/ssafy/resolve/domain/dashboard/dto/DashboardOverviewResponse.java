package com.ssafy.resolve.domain.dashboard.dto;

import java.util.List;

public record DashboardOverviewResponse(
        DashboardSummaryResponse summary,
        List<CategoryBalanceResponse> categoryBalances,
        List<WeakConceptResponse> weakConcepts,
        List<DailyTrendResponse> recentTrends
) {
}