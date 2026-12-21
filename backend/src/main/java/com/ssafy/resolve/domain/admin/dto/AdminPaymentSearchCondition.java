package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** 주문일(created_at) 기준 기간 [from, to). keyword: 주문번호 일치 · 회원 이메일 · 닉네임 부분 일치 */
public record AdminPaymentSearchCondition(
        String status,
        String planCode,
        Long memberId,
        String keyword,
        LocalDateTime from,
        LocalDateTime to,
        int size,
        int offset
) {
}
