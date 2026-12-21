package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/** 일별 금액 · 건수 (결제 완료는 승인일, 취소는 취소일 기준) */
public record AdminPaymentDailyRow(LocalDate date, long amount, long orders) {
}
