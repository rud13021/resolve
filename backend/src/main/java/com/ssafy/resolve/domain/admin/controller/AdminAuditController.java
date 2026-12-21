package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogResponse;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.service.AdminAuditService;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. */
@Tag(name = "관리자 - 활동 로그", description = "관리자 활동 로그 · 회원 제재 이력 (F1330)")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminAuditController {

    private final AdminAuditService adminAuditService;

    @Operation(summary = "관리자 활동 로그",
            description = "F1330 · 최신순. 관리자 · 활동 종류 · 대상 · 기간(from ~ to, 둘 다 포함)으로 거를 수 있습니다. page 는 0부터")
    @GetMapping("/audit-logs")
    public ApiResponse<PageResponse<AdminAuditLogResponse>> getLogs(
            @RequestParam(required = false) Long adminId,
            @Parameter(description = "MEMBER_SUSPEND, BOARD_HIDE, REPORT_RESOLVE, PROBLEM_UPDATE 등")
            @RequestParam(required = false) AdminActionType actionType,
            @Parameter(description = "MEMBER | BOARD | COMMENT | PROBLEM | PROBLEM_REPORT")
            @RequestParam(required = false) AdminTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @Parameter(description = "yyyy-MM-dd") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "yyyy-MM-dd") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminAuditService.getLogs(adminId, actionType, targetType, targetId, from, to, page, size));
    }

    @Operation(summary = "회원 제재 이력",
            description = "F1330 · 그 회원의 정지 · 해제와, 그 회원이 쓴 글 · 댓글의 숨김 · 삭제 · 신고 처리 (최신 50건). 없는 회원이면 404")
    @GetMapping("/members/{memberId}/audit-logs")
    public ApiResponse<List<AdminAuditLogResponse>> getMemberHistory(@PathVariable Long memberId) {
        return ApiResponse.ok(adminAuditService.getMemberHistory(memberId));
    }
}
