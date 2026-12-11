package com.ssafy.resolve.domain.payment.dto;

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
public class PaymentOrder {
    private Long paymentId;
    private String orderId;
    private Long memberId;
    private String paymentKey;
    private String planCode;
    private String orderName;
    private Integer amount;
    private int grantedDays;
    private int grantedCredit;
    private String status;
    private String method;
    private String receiptUrl;
    private String cancelReason;
    private LocalDateTime approvedAt;
    private LocalDateTime canceledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}