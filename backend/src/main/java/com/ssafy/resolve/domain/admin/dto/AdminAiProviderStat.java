package com.ssafy.resolve.domain.admin.dto;

/**
 * 성공한 AI 호출의 모델 비율 (F1328). provider 는 used_model 의 앞부분:
 * gms(SSAFY GMS, 기본) · gateway(공용 Gemini Gateway, 1차 폴백) · gemini(개인 Gemini API, 2차 폴백).
 * ratio 는 성공 호출 중 % (소수 첫째 자리)
 */
public record AdminAiProviderStat(
        String provider,
        String usedModel,
        long calls,
        double ratio
) {
}
