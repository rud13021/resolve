package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminMembershipResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentResponse;
import com.ssafy.resolve.domain.admin.dto.AdminPaymentSummaryResponse;
import com.ssafy.resolve.domain.admin.service.AdminPaymentService;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 조회 전용. 환불 · 결제 취소 · 크레딧 지급 API 는 두지 않는다. */
@Tag(name = "관리자 - 결제 조회", description = "주문 목록 · 매출 집계 · 회원 멤버십 (F1333, 조회 전용)")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminPaymentController {

    private final AdminPaymentService adminPaymentService;

    @Operation(summary = "결제 주문 목록", description = "F1333 · 주문일 최신순. 기간은 주문일 기준(둘 다 포함)")
    @GetMapping("/payments")
    public ApiResponse<PageResponse<AdminPaymentResponse>> getPayments(
            @Parameter(description = "READY | DONE | CANCELED | FAILED") @RequestParam(required = false) String status,
            @RequestParam(required = false) String planCode,
            @RequestParam(required = false) Long memberId,
            @Parameter(description = "주문번호 일치 · 회원 이메일 · 닉네임") @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminPaymentService.getPayments(status, planCode, memberId, keyword, from, to, page, size));
    }

    @Operation(summary = "매출 집계", description = "F1333 · 최근 days 일(1 ~ 90). 매출은 결제 완료 주문의 승인일, 취소는 취소일 기준")
    @GetMapping("/payments/summary")
    public ApiResponse<AdminPaymentSummaryResponse> getSummary(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(adminPaymentService.getSummary(days));
    }

    @Operation(summary = "회원 멤버십 상태", description = "F1333 · 플랜 · PRO 만료 · AI 크레딧 · 결제 합계 · 최근 주문 5건")
    @GetMapping("/members/{memberId}/membership")
    public ApiResponse<AdminMembershipResponse> getMembership(@PathVariable Long memberId) {
        return ApiResponse.ok(adminPaymentService.getMembership(memberId));
    }
}
