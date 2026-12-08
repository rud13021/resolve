package com.ssafy.resolve.domain.ai.controller;

import com.ssafy.resolve.domain.ai.dto.AiCoachingLogResponse;
import com.ssafy.resolve.domain.ai.dto.AiTutorRequest;
import com.ssafy.resolve.domain.ai.dto.AiTutorResponse;
import com.ssafy.resolve.domain.ai.dto.AiVisionGradeResponse;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReportRequest;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReportResponse;
import com.ssafy.resolve.domain.ai.service.AiService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "AI 튜터 · Vision 채점 · 주간 리포트",
        description = "FastAPI AI 서버 연동 (선수 개념 역추적 튜터, 손글씨 과정 채점, 주간 메타인지 리포트)")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @Operation(summary = "AI 선수 개념 역추적 RAG 튜터 진단",
            description = "문제와 선수 개념 트리를 바탕으로 오답 원인·단계별 풀이를 생성하고 이력을 저장합니다.")
    @PostMapping("/tutor")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AiTutorResponse> diagnoseWithTutor(
            @LoginMember Long memberId,
            @Valid @RequestBody AiTutorRequest request) {
        return ApiResponse.ok(aiService.diagnoseWithTutor(memberId, request), "AI 튜터 진단이 완료되었습니다.");
    }

    @Operation(summary = "손글씨 풀이 노트 Vision 채점 & 단계별 첨삭",
            description = "손글씨 풀이 사진(JPG/PNG/WEBP, 최대 10MB)을 OCR·검산하여 부분점수(0~100)와 오류 단계를 첨삭합니다.")
    @PostMapping(value = "/vision-grade", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AiVisionGradeResponse> gradeHandwriting(
            @LoginMember Long memberId,
            @RequestParam Long problemId,
            @RequestPart("image") MultipartFile image,
            @RequestParam(required = false) Long detailId,
            @RequestParam(required = false) String submittedAnswer) {
        return ApiResponse.ok(
                aiService.gradeHandwriting(memberId, problemId, detailId, submittedAnswer, image),
                "손글씨 Vision 채점이 완료되었습니다."
        );
    }

    @Operation(summary = "내 AI 코칭 · Vision 채점 이력 목록",
            description = "problemId, coachingType(RAG_TUTOR/VISION_GRADING)으로 필터링하여 최신순 조회합니다.")
    @GetMapping("/coaching-logs")
    public ApiResponse<PageResponse<AiCoachingLogResponse>> getCoachingLogs(
            @LoginMember Long memberId,
            @RequestParam(required = false) Long problemId,
            @RequestParam(required = false) String coachingType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(aiService.getCoachingLogs(memberId, problemId, coachingType, page, size));
    }

    @Operation(summary = "AI 코칭 · Vision 채점 이력 단건 상세")
    @GetMapping("/coaching-logs/{coachingId}")
    public ApiResponse<AiCoachingLogResponse> getCoachingLogDetail(
            @LoginMember Long memberId,
            @PathVariable Long coachingId) {
        return ApiResponse.ok(aiService.getCoachingLogDetail(memberId, coachingId));
    }

    @Operation(summary = "AI 주간 메타인지 리포트 생성",
            description = "최근 N일(기본 7일) 풀이 통계와 뿌리 선수 개념을 분석해 주간 리포트를 생성·저장합니다.")
    @PostMapping("/reports/weekly")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AiWeeklyReportResponse> generateWeeklyReport(
            @LoginMember Long memberId,
            @Valid @RequestBody(required = false) AiWeeklyReportRequest request) {
        int days = request != null ? request.resolvedDays() : 7;
        return ApiResponse.ok(aiService.generateWeeklyReport(memberId, days), "주간 메타인지 리포트가 생성되었습니다.");
    }

    @Operation(summary = "내 주간 메타인지 리포트 목록")
    @GetMapping("/reports/weekly")
    public ApiResponse<List<AiWeeklyReportResponse>> getWeeklyReports(@LoginMember Long memberId) {
        return ApiResponse.ok(aiService.getWeeklyReports(memberId));
    }

    @Operation(summary = "주간 메타인지 리포트 단건 상세")
    @GetMapping("/reports/weekly/{reportId}")
    public ApiResponse<AiWeeklyReportResponse> getWeeklyReportDetail(
            @LoginMember Long memberId,
            @PathVariable Long reportId) {
        return ApiResponse.ok(aiService.getWeeklyReportDetail(memberId, reportId));
    }
}