package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** 관리자 결제 주문 1행 (조회 전용). paymentKey · 영수증 주소는 돌려주지 않는다. */
public record AdminPaymentResponse(
        Long paymentId,
        String orderId,
        Long memberId,
        String memberNickname,
        String memberEmail,
        String planCode,
        String orderName,
        int amount,
        String status,
        String method,
        String cancelReason,
        LocalDateTime approvedAt,
        LocalDateTime canceledAt,
        LocalDateTime createdAt
) {
}
