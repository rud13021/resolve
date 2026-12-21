package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminProblemActiveRequest;
import com.ssafy.resolve.domain.admin.dto.AdminProblemActiveResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemQualityResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemReportHandleRequest;
import com.ssafy.resolve.domain.admin.dto.AdminProblemReportResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminProblemUpdateRequest;
import com.ssafy.resolve.domain.admin.service.AdminProblemService;
import com.ssafy.resolve.domain.report.dto.ReportStatus;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 문제", description = "문제 데이터 관리 (F1320), 문제 오류 신고 처리 (F1326), 품질 지표 (F1327)")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminProblemController {

    private final AdminProblemService adminProblemService;

    @Operation(summary = "문제 목록 (비활성 포함)",
            description = "F1320 · 문제 번호순. keyword 는 문제 코드 · 본문에서 찾습니다. reported=true 면 처리 중 오류 신고가 있는 문제만")
    @GetMapping("/problems")
    public ApiResponse<PageResponse<AdminProblemSummaryResponse>> getProblems(
            @RequestParam(required = false) String school,
            @RequestParam(required = false) String grade,
            @RequestParam(required = false) String category,
            @Parameter(description = "하 | 중 | 상") @RequestParam(required = false) String difficulty,
            @Parameter(description = "객관식 | 주관식") @RequestParam(required = false) String problemType,
            @RequestParam(required = false) Integer conceptId,
            @Parameter(description = "true: 활성만, false: 비활성만, 생략: 전체") @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean reported,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminProblemService.getProblems(school, grade, category, difficulty, problemType,
                conceptId, active, reported, keyword, page, size));
    }

    @Operation(summary = "문제 품질 지표",
            description = "F1327 · 제출 10회 이상 · 정답률 10% 미만 문제와 오류 신고가 많은 문제 (각 최대 20개)")
    @GetMapping("/problems/quality")
    public ApiResponse<AdminProblemQualityResponse> getQuality() {
        return ApiResponse.ok(adminProblemService.getQuality());
    }

    @Operation(summary = "문제 상세 (비활성 포함)", description = "F1320 · 본문 · 보기 · 해설은 원문(LaTeX · HTML) 그대로")
    @GetMapping("/problems/{problemId}")
    public ApiResponse<AdminProblemDetailResponse> getProblem(@PathVariable Long problemId) {
        return ApiResponse.ok(adminProblemService.getProblem(problemId));
    }

    @Operation(summary = "문제 활성 / 비활성",
            description = "F1320 · 비활성 문제는 문제 은행 목록 · 추천 · 진단 · 산책로에서 빠집니다. 이미 연결된 기록에서는 계속 보입니다.")
    @PatchMapping("/problems/{problemId}/active")
    public ApiResponse<AdminProblemActiveResponse> setActive(@LoginMember Long adminId, @PathVariable Long problemId,
                                                             @Valid @RequestBody AdminProblemActiveRequest request) {
        return ApiResponse.ok(adminProblemService.setActive(adminId, problemId, request.active()));
    }

    @Operation(summary = "문제 내용 수정",
            description = "F1320 · questionText · choices · answer · solution 중 바꾸는 칸만 보냅니다. 이미 채점된 기록은 다시 채점하지 않습니다.")
    @PutMapping("/problems/{problemId}")
    public ApiResponse<AdminProblemDetailResponse> updateProblem(@LoginMember Long adminId,
                                                                 @PathVariable Long problemId,
                                                                 @Valid @RequestBody AdminProblemUpdateRequest request) {
        return ApiResponse.ok(adminProblemService.updateProblem(adminId, problemId, request), "문제를 수정했습니다.");
    }

    @Operation(summary = "문제 오류 신고 목록", description = "F1326 · 대기 중은 먼저 들어온 순, 그 밖은 최신순")
    @GetMapping("/problem-reports")
    public ApiResponse<PageResponse<AdminProblemReportResponse>> getReports(
            @Parameter(description = "PENDING | RESOLVED | REJECTED, 생략: 전체") @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) Long problemId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminProblemService.getReports(status, problemId, page, size));
    }

    @Operation(summary = "문제 오류 신고 처리", description = "F1326 · RESOLVED(확인 · 수정함) 또는 REJECTED(오류 아님). 이미 처리된 신고는 409")
    @PatchMapping("/problem-reports/{problemReportId}")
    public ApiResponse<AdminProblemReportResponse> handleReport(@LoginMember Long adminId,
                                                                @PathVariable Long problemReportId,
                                                                @Valid @RequestBody AdminProblemReportHandleRequest request) {
        return ApiResponse.ok(adminProblemService.handleReport(adminId, problemReportId, request.status()),
                "오류 신고를 처리했습니다.");
    }
}
