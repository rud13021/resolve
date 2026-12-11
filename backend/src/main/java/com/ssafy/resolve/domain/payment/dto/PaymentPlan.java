package com.ssafy.resolve.domain.payment.dto;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PaymentPlan {

    PASS_7D(
            "PASS_7D",
            "PASS",
            "시험기간 7일 벼락치기 패스",
            "7일간 AI 튜터 · 손글씨 Vision 채점 · 주간 리포트 무제한 + PRO 배지",
            2900,
            7,
            0,
            "시험 직전 추천",
            false
    ),
    PRO_30D(
            "PRO_30D",
            "PASS",
            "Re:Solve Pro 30일 패스",
            "30일간 모든 AI 코칭 무제한 + PRO 배지 + 스페셜 성취 뱃지 해금",
            5900,
            30,
            0,
            "인기",
            true
    ),
    PRO_90D(
            "PRO_90D",
            "PASS",
            "한 학기(90일) 올인원 패스",
            "90일간 모든 AI 코칭 무제한 (월 4,630원꼴 · 22% 할인) + PRO 배지",
            13900,
            90,
            0,
            "최대 할인",
            false
    ),
    CREDIT_15(
            "CREDIT_15",
            "CREDIT",
            "AI 정밀 첨삭 15크레딧",
            "일일 무료 5회 소진 후 1회씩 차감 · 유효기간 없이 영구 보관",
            1900,
            0,
            15,
            "가볍게 시작",
            false
    ),
    CREDIT_50(
            "CREDIT_50",
            "CREDIT",
            "AI 정밀 첨삭 50+5크레딧",
            "보너스 5회 포함 총 55크레딧 (회당 89원) · 유효기간 없음",
            4900,
            0,
            55,
            "보너스 +5",
            false
    );

    private final String planCode;
    private final String category; // PASS | CREDIT
    private final String name;
    private final String description;
    private final int amount;
    private final int grantDays;
    private final int grantCredits;
    private final String badge;
    private final boolean recommended;

    public static PaymentPlan fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_PLAN);
        }
        return Arrays.stream(values())
                .filter(p -> p.planCode.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_PAYMENT_PLAN));
    }
}