package com.ssafy.resolve.domain.dashboard.controller;

import com.ssafy.resolve.domain.dashboard.dto.CategoryBalanceResponse;
import com.ssafy.resolve.domain.dashboard.dto.DashboardOverviewResponse;
import com.ssafy.resolve.domain.dashboard.dto.DashboardSummaryResponse;
import com.ssafy.resolve.domain.dashboard.dto.WeakConceptResponse;
import com.ssafy.resolve.domain.dashboard.service.DashboardService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "메타인지 대시보드", description = "학습 요약 · 영역별 정답률 vs Vision 부분점수 · 취약 개념 TOP 5")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "대시보드 통합 조회", description = "요약 · 영역 밸런스 · 취약 개념 TOP 5 · 최근 7일 추이를 한 번에 반환합니다.")
    @GetMapping("/overview")
    public ApiResponse<DashboardOverviewResponse> getOverview(@LoginMember Long memberId) {
        return ApiResponse.ok(dashboardService.getOverview(memberId));
    }

    @Operation(summary = "학습 요약 카드")
    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryResponse> getSummary(@LoginMember Long memberId) {
        return ApiResponse.ok(dashboardService.getSummary(memberId));
    }

    @Operation(summary = "영역별 밸런스 (정답률 vs Vision 부분점수)")
    @GetMapping("/category-balance")
    public ApiResponse<List<CategoryBalanceResponse>> getCategoryBalance(@LoginMember Long memberId) {
        return ApiResponse.ok(dashboardService.getCategoryBalances(memberId));
    }

    @Operation(summary = "반복 오답 취약 개념 TOP 5 + 뿌리 선수 개념")
    @GetMapping("/weak-concepts")
    public ApiResponse<List<WeakConceptResponse>> getWeakConcepts(@LoginMember Long memberId) {
        return ApiResponse.ok(dashboardService.getWeakConcepts(memberId));
    }
}