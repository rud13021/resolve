package com.ssafy.resolve.domain.admin.dto;

/** 기간 합계 (금액 · 건수) */
public record AdminPaymentTotal(long amount, long orders) {
}
