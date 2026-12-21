package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminActivityResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAiStatsResponse;
import com.ssafy.resolve.domain.admin.dto.AdminLearningStatsResponse;
import com.ssafy.resolve.domain.admin.dto.AdminStatsSummaryResponse;
import com.ssafy.resolve.domain.admin.service.AdminAiStatsService;
import com.ssafy.resolve.domain.admin.service.AdminAuditService;
import com.ssafy.resolve.domain.admin.service.AdminLearningStatsService;
import com.ssafy.resolve.domain.admin.service.AdminStatsService;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. 집계 값만 돌려준다. */
@Tag(name = "관리자 - 통계", description = "대시보드 요약 · 최근 활동 · AI 모니터링 · 학습 통계 (F1321, F1328, F1331, F1332)")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService adminStatsService;
    private final AdminAiStatsService adminAiStatsService;
    private final AdminLearningStatsService adminLearningStatsService;
    private final AdminAuditService adminAuditService;

    @Operation(summary = "서비스 요약 통계",
            description = "F1321 · 회원 수, 오늘 지표, 최근 days 일(오늘 포함) 일별 추이. 데이터가 없는 날도 0 으로 채웁니다. days 는 1~90")
    @GetMapping("/summary")
    public ApiResponse<AdminStatsSummaryResponse> getSummary(
            @Parameter(description = "1~90, 기본 7") @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(adminStatsService.getSummary(days));
    }

    @Operation(summary = "AI 모니터링 통계",
            description = "F1328 · 최근 days 일(오늘 포함) AI 서버 호출의 유형별 호출 수 · 실패율 · 평균 / p95 응답 시간, 모델 비율, 일별 추이. days 는 1~90")
    @GetMapping("/ai")
    public ApiResponse<AdminAiStatsResponse> getAiStats(
            @Parameter(description = "1~90, 기본 7") @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(adminAiStatsService.getStats(days));
    }

    @Operation(summary = "학습 통계",
            description = "F1332 · 영역별 정답률, 정답률이 낮은 개념 TOP 10 (풀이 수 minAttempts 이상), 학교급 · 학년별 활성 회원 분포")
    @GetMapping("/learning")
    public ApiResponse<AdminLearningStatsResponse> getLearningStats(
            @Parameter(description = "취약 개념 최소 풀이 수 1~1000, 기본 10")
            @RequestParam(defaultValue = "" + AdminLearningStatsService.DEFAULT_MIN_ATTEMPTS) int minAttempts) {
        return ApiResponse.ok(adminLearningStatsService.getStats(minAttempts));
    }

    @Operation(summary = "최근 활동", description = "F1331 · 최근 가입과 관리자 활동을 시각 순으로 섞어 limit 건 (1~30, 기본 10)")
    @GetMapping("/activity")
    public ApiResponse<List<AdminActivityResponse>> getRecentActivities(
            @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(adminAuditService.getRecentActivities(limit));
    }
}
