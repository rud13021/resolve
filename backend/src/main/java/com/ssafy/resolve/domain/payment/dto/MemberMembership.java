package com.ssafy.resolve.domain.payment.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberMembership {
    private Long memberId;
    private String planType;
    private LocalDateTime proExpiresAt;
    private int aiCredits;
    private int dailyFreeUsed;
    private LocalDate dailyUsageDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}