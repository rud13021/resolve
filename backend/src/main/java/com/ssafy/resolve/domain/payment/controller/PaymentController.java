package com.ssafy.resolve.domain.payment.controller;

import com.ssafy.resolve.domain.payment.dto.PaymentDtos.CancelRequest;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmRequest;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.ConfirmResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.MembershipStatusResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.OrderResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.PlanResponse;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.PrepareRequest;
import com.ssafy.resolve.domain.payment.dto.PaymentDtos.PrepareResponse;
import com.ssafy.resolve.domain.payment.service.PaymentService;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.auth.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Payment & Membership", description = "토스페이먼츠 결제 · PRO 멤버십 · AI 크레딧")
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "결제 상품(요금제/크레딧) 목록 조회")
    @GetMapping("/plans")
    public ApiResponse<List<PlanResponse>> getPlans() {
        return ApiResponse.ok(paymentService.getPlans());
    }

    @Operation(summary = "내 멤버십 상태 및 AI 무료 잔여 횟수/크레딧 조회")
    @GetMapping("/membership")
    public ApiResponse<MembershipStatusResponse> getMyMembership(@LoginMember Long memberId) {
        return ApiResponse.ok(paymentService.getMembershipStatus(memberId));
    }

    @Operation(summary = "결제 주문 준비 (orderId 및 서버 확정 금액 발급)")
    @PostMapping("/prepare")
    public ApiResponse<PrepareResponse> prepareOrder(
            @LoginMember Long memberId,
            @Valid @RequestBody PrepareRequest request
    ) {
        return ApiResponse.ok(paymentService.prepareOrder(memberId, request.planCode()));
    }

    @Operation(summary = "토스페이먼츠 결제 최종 승인 및 PRO/크레딧 즉시 지급")
    @PostMapping("/confirm")
    public ApiResponse<ConfirmResponse> confirmOrder(
            @LoginMember Long memberId,
            @Valid @RequestBody ConfirmRequest request
    ) {
        return ApiResponse.ok(paymentService.confirmOrder(memberId, request), "결제가 완료되었습니다.");
    }

    @Operation(summary = "내 결제 내역 및 영수증 목록 조회")
    @GetMapping("/orders")
    public ApiResponse<PageResponse<OrderResponse>> getMyOrders(
            @LoginMember Long memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(paymentService.getMyOrders(memberId, page, size));
    }

    @Operation(summary = "결제 취소(환불) 및 지급 혜택 회수")
    @PostMapping("/orders/{orderId}/cancel")
    public ApiResponse<ConfirmResponse> cancelOrder(
            @LoginMember Long memberId,
            @PathVariable String orderId,
            @Valid @RequestBody(required = false) CancelRequest request
    ) {
        String reason = request != null ? request.cancelReason() : null;
        return ApiResponse.ok(
                paymentService.cancelOrder(memberId, orderId, reason),
                "결제가 취소되었습니다."
        );
    }
}