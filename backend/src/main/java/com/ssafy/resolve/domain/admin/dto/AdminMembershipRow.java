package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** member_membership 1행 (없을 수 있다: 결제 · AI 사용 전 회원) */
public record AdminMembershipRow(
        String planType,
        LocalDateTime proExpiresAt,
        int aiCredits,
        int dailyFreeUsed,
        LocalDate dailyUsageDate
) {
}
