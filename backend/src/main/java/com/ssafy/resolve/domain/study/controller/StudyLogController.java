package com.ssafy.resolve.domain.study.controller;

import com.ssafy.resolve.domain.study.dto.DiagnosticSubmitRequest;
import com.ssafy.resolve.domain.study.dto.DiagnosticSubmitResponse;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitRequest;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitResponse;
import com.ssafy.resolve.domain.study.dto.StudyLogDetailResponse;
import com.ssafy.resolve.domain.study.dto.StudyLogRequest;
import com.ssafy.resolve.domain.study.dto.StudyLogSummaryResponse;
import com.ssafy.resolve.domain.study.service.StudyLogService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학습 기록 · 채점", description = "일일 학습 세션 CRUD · 문제 제출 자동 채점 · 3분 진단 일괄 제출")
@RestController
@RequestMapping("/api/study-logs")
@RequiredArgsConstructor
public class StudyLogController {

    private final StudyLogService studyLogService;

    @Operation(summary = "내 학습 기록 목록", description = "기간별 일일 학습 세션과 문항 수·정답 수를 조회합니다.")
    @GetMapping
    public ApiResponse<List<StudyLogSummaryResponse>> getMyLogs(
            @LoginMember Long memberId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ApiResponse.ok(studyLogService.getMyLogs(memberId, fromDate, toDate));
    }

    @Operation(summary = "학습 기록 상세", description = "세션 정보와 소속 문제 풀이 상세 목록을 조회합니다.")
    @GetMapping("/{logId}")
    public ApiResponse<StudyLogDetailResponse> getLogDetail(
            @LoginMember Long memberId,
            @PathVariable Long logId) {
        return ApiResponse.ok(studyLogService.getLogDetail(memberId, logId));
    }

    @Operation(summary = "학습 세션 생성")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> createLog(
            @LoginMember Long memberId,
            @Valid @RequestBody StudyLogRequest request) {
        Long logId = studyLogService.createLog(memberId, request);
        return ApiResponse.ok(Map.of("logId", logId), "학습 기록이 생성되었습니다.");
    }

    @Operation(summary = "학습 세션 수정")
    @PutMapping("/{logId}")
    public ApiResponse<Void> updateLog(
            @LoginMember Long memberId,
            @PathVariable Long logId,
            @Valid @RequestBody StudyLogRequest request) {
        studyLogService.updateLog(memberId, logId, request);
        return ApiResponse.ok(null, "학습 기록이 수정되었습니다.");
    }

    @Operation(summary = "학습 세션 삭제")
    @DeleteMapping("/{logId}")
    public ApiResponse<Void> deleteLog(
            @LoginMember Long memberId,
            @PathVariable Long logId) {
        studyLogService.deleteLog(memberId, logId);
        return ApiResponse.ok(null, "학습 기록이 삭제되었습니다.");
    }

    @Operation(summary = "문제 답안 제출 & 자동 채점",
            description = "logId를 생략하면 오늘 날짜 세션에 자동 기록되며, 오답 시 오답노트에 자동 등록됩니다.")
    @PostMapping("/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProblemSubmitResponse> submitProblem(
            @LoginMember Long memberId,
            @Valid @RequestBody ProblemSubmitRequest request) {
        return ApiResponse.ok(studyLogService.submitProblem(memberId, request), "채점이 완료되었습니다.");
    }

    @Operation(summary = "3분 개념 진단 일괄 제출",
            description = "5문항 답안을 일괄 채점하여 진단 세션을 생성하고, 영역별 정답률과 최취약 영역을 반환합니다.")
    @PostMapping("/diagnostic-submit")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<DiagnosticSubmitResponse> submitDiagnostic(
            @LoginMember Long memberId,
            @Valid @RequestBody DiagnosticSubmitRequest request) {
        return ApiResponse.ok(studyLogService.submitDiagnostic(memberId, request), "3분 개념 진단이 완료되었습니다.");
    }
}