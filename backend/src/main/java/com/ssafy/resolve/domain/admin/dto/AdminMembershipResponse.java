package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 회원 멤버십 상태 (조회 전용). proActive = PRO 이고 만료 시각이 지금보다 뒤.
 * paidOrders · totalPaid 는 지금 DONE 인 주문 전체, recentPayments 는 최근 주문 5건(상태 무관)
 */
public record AdminMembershipResponse(
        Long memberId,
        String planType,
        boolean proActive,
        LocalDateTime proExpiresAt,
        int aiCredits,
        int dailyFreeUsed,
        LocalDate dailyUsageDate,
        long paidOrders,
        long totalPaid,
        List<AdminPaymentResponse> recentPayments
) {
}
