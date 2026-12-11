package com.ssafy.resolve.domain.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record PlanResponse(
            String planCode,
            String category,
            String name,
            String description,
            int amount,
            int grantDays,
            int grantCredits,
            String badge,
            boolean recommended
    ) {
        public static PlanResponse from(PaymentPlan plan) {
            return new PlanResponse(
                    plan.getPlanCode(),
                    plan.getCategory(),
                    plan.getName(),
                    plan.getDescription(),
                    plan.getAmount(),
                    plan.getGrantDays(),
                    plan.getGrantCredits(),
                    plan.getBadge(),
                    plan.isRecommended()
            );
        }
    }

    public record MembershipStatusResponse(
            String planType,
            boolean proActive,
            LocalDateTime proExpiresAt,
            long remainingProDays,
            int dailyFreeLimit,
            int dailyFreeUsed,
            int dailyFreeRemaining,
            int aiCredits,
            boolean canUseAi
    ) {
    }

    public record PrepareRequest(
            @NotBlank(message = "결제 상품을 선택해 주세요.")
            String planCode
    ) {
    }

    public record PrepareResponse(
            String orderId,
            String orderName,
            String planCode,
            int amount,
            String customerKey,
            String customerEmail,
            String customerName
    ) {
    }

    public record ConfirmRequest(
            @NotBlank(message = "paymentKey 가 누락되었습니다.")
            String paymentKey,
            @NotBlank(message = "orderId 가 누락되었습니다.")
            String orderId,
            @NotNull(message = "결제 금액이 누락되었습니다.")
            @Positive(message = "결제 금액은 0보다 커야 합니다.")
            Integer amount
    ) {
    }

    public record CancelRequest(
            @Size(max = 200, message = "취소 사유는 200자 이하로 입력해 주세요.")
            String cancelReason
    ) {
    }

    public record OrderResponse(
            Long paymentId,
            String orderId,
            String planCode,
            String orderName,
            Integer amount,
            int grantedDays,
            int grantedCredit,
            String status,
            String method,
            String receiptUrl,
            String cancelReason,
            LocalDateTime approvedAt,
            LocalDateTime canceledAt,
            LocalDateTime createdAt,
            boolean cancelable
    ) {
    }

    public record ConfirmResponse(
            OrderResponse order,
            MembershipStatusResponse membership
    ) {
    }
}