package com.ssafy.resolve.domain.report.controller;

import com.ssafy.resolve.domain.report.dto.ProblemReportRequest;
import com.ssafy.resolve.domain.report.dto.ReportRequest;
import com.ssafy.resolve.domain.report.service.ReportService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "신고", description = "게시글 · 댓글 신고 (F1323), 문제 오류 신고 (F1325)")
@RestController
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "게시글 · 댓글 신고",
            description = "F1323 · 내 글 · 댓글은 400, 같은 대상을 다시 신고하면 409. 신고가 쌓이면 관리자 확인 전에 자동으로 숨겨질 수 있습니다.")
    @PostMapping("/api/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> report(@LoginMember Long memberId,
                                                 @Valid @RequestBody ReportRequest request) {
        Long reportId = reportService.report(memberId, request);
        return ApiResponse.ok(Map.of("reportId", reportId), "신고가 접수되었습니다.");
    }

    @Operation(summary = "문제 오류 신고",
            description = "F1325 · 문제 · 정답 · 해설 오류를 알립니다. 같은 문제에 처리 중인 내 신고가 있으면 409")
    @PostMapping("/api/problems/{problemId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> reportProblem(@LoginMember Long memberId, @PathVariable Long problemId,
                                                        @Valid @RequestBody ProblemReportRequest request) {
        Long problemReportId = reportService.reportProblem(memberId, problemId, request);
        return ApiResponse.ok(Map.of("problemReportId", problemReportId), "오류 신고가 접수되었습니다.");
    }
}
