package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

public record AdminPaymentDailyStat(
        LocalDate date,
        long revenue,
        long paidOrders,
        long canceledAmount,
        long canceledOrders
) {
}
