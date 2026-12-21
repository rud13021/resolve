package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminReportDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleRequest;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportSummaryResponse;
import com.ssafy.resolve.domain.admin.service.AdminReportService;
import com.ssafy.resolve.domain.report.dto.ReportStatus;
import com.ssafy.resolve.domain.report.dto.ReportTargetType;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 신고", description = "게시글 · 댓글 신고 처리 (F1324)")
@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

    private final AdminReportService adminReportService;

    @Operation(summary = "신고 큐", description = "F1324 · 같은 대상의 신고를 묶어 누적 건수와 함께 보여 줍니다. 대기 중은 신고 많은 순")
    @GetMapping
    public ApiResponse<PageResponse<AdminReportSummaryResponse>> getReports(
            @Parameter(description = "PENDING(기본) | RESOLVED | REJECTED") @RequestParam(required = false) ReportStatus status,
            @Parameter(description = "BOARD | COMMENT, 생략: 전체") @RequestParam(required = false) ReportTargetType targetType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminReportService.getReports(status, targetType, page, size));
    }

    @Operation(summary = "신고 대상 상세", description = "F1324 · 대상 원문(숨긴 것도 그대로)과 들어온 신고 전체")
    @GetMapping("/{targetType}/{targetId}")
    public ApiResponse<AdminReportDetailResponse> getReport(@PathVariable ReportTargetType targetType,
                                                            @PathVariable Long targetId) {
        return ApiResponse.ok(adminReportService.getReport(targetType, targetId));
    }

    @Operation(summary = "신고 처리",
            description = "F1324 · 같은 대상의 대기 중 신고를 한꺼번에 처리합니다. RESOLVE 는 대상 숨김 · 작성자 정지를 함께 할 수 있고, REJECT 는 숨겨진 대상을 되돌릴 수 있습니다.")
    @PatchMapping("/{targetType}/{targetId}")
    public ApiResponse<AdminReportHandleResponse> handle(@LoginMember Long adminId,
                                                         @PathVariable ReportTargetType targetType,
                                                         @PathVariable Long targetId,
                                                         @Valid @RequestBody AdminReportHandleRequest request) {
        AdminReportHandleResponse result = adminReportService.handle(adminId, targetType, targetId, request);
        return ApiResponse.ok(result, "신고를 처리했습니다.");
    }
}
