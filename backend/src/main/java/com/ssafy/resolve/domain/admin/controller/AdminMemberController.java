package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminMemberDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMemberStatusRequest;
import com.ssafy.resolve.domain.admin.dto.AdminMemberSummaryResponse;
import com.ssafy.resolve.domain.admin.service.AdminMemberService;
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

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. (토큰 없음 401, 일반 회원 403) */
@Tag(name = "관리자 - 회원", description = "회원 목록 · 상세 · 정지 / 해제 (F1318)")
@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    @Operation(summary = "회원 목록", description = "F1318 · keyword 는 이메일 · 아이디 · 닉네임 부분 일치. 최신 가입순. page 는 0부터")
    @GetMapping
    public ApiResponse<PageResponse<AdminMemberSummaryResponse>> getMembers(
            @RequestParam(required = false) String keyword,
            @Parameter(description = "ACTIVE | INACTIVE | SUSPENDED") @RequestParam(required = false) String status,
            @Parameter(description = "LOCAL | GOOGLE") @RequestParam(required = false) String provider,
            @Parameter(description = "ROLE_USER | ROLE_ADMIN") @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminMemberService.getMembers(keyword, status, provider, role, page, size));
    }

    @Operation(summary = "회원 상세", description = "F1318 · 글 · 댓글 · 풀이 수와 정지 정보를 포함합니다.")
    @GetMapping("/{memberId}")
    public ApiResponse<AdminMemberDetailResponse> getMember(@PathVariable Long memberId) {
        return ApiResponse.ok(adminMemberService.getMember(memberId));
    }

    @Operation(summary = "회원 정지 / 해제",
            description = "F1318 · { status: SUSPENDED, reason } 또는 { status: ACTIVE }. 자기 자신 · 다른 관리자는 403, 탈퇴 회원은 409")
    @PatchMapping("/{memberId}/status")
    public ApiResponse<AdminMemberDetailResponse> changeStatus(@LoginMember Long adminId, @PathVariable Long memberId,
                                                               @Valid @RequestBody AdminMemberStatusRequest request) {
        return ApiResponse.ok(adminMemberService.changeStatus(adminId, memberId, request));
    }
}
