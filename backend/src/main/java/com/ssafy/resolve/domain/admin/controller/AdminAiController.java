package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminAiFailureResponse;
import com.ssafy.resolve.domain.admin.service.AdminAiStatsService;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. 회원 정보 · 요청 내용은 돌려주지 않는다. */
@Tag(name = "관리자 - AI 모니터링", description = "AI 서버 호출 실패 목록 (F1329)")
@RestController
@RequestMapping("/api/admin/ai")
@RequiredArgsConstructor
public class AdminAiController {

    private final AdminAiStatsService adminAiStatsService;

    @Operation(summary = "AI 호출 실패 목록", description = "F1329 · 최신순. 오류 메시지는 HTTP 상태 · 예외 종류만 담습니다. page 는 0부터")
    @GetMapping("/failures")
    public ApiResponse<PageResponse<AdminAiFailureResponse>> getFailures(
            @Parameter(description = "RAG_TUTOR | VISION_GRADING | WEEKLY_REPORT, 생략: 전체")
            @RequestParam(required = false) AiCallType callType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminAiStatsService.getFailures(callType, page, size));
    }
}
