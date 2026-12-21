package com.ssafy.resolve.domain.admin.dto;

import java.util.List;

/**
 * 결제 집계 (조회 전용). revenue · paidOrders 는 지금 DONE 인 주문의 승인일 기준,
 * canceledAmount · canceledOrders 는 CANCELED 주문의 취소일 기준. proActiveMembers 는 지금 PRO 기간이 남은 회원 수
 */
public record AdminPaymentSummaryResponse(
        int days,
        long revenue,
        long paidOrders,
        long canceledAmount,
        long canceledOrders,
        long proActiveMembers,
        List<AdminPaymentDailyStat> daily,
        List<AdminPlanRevenue> byPlan
) {
}
