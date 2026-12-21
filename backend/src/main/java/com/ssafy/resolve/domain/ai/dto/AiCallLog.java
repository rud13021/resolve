package com.ssafy.resolve.domain.ai.dto;

/**
 * ai_call_log 한 줄 (FastAPI 호출 한 번). 성공 · 실패 모두 남긴다.
 * errorMessage 는 HTTP 상태 · 예외 종류만 담는다. (요청 · 응답 본문은 학생 답안 · 질문이 들어 있을 수 있어 담지 않는다)
 */
public record AiCallLog(
        Long memberId,
        String callType,
        String usedModel,
        boolean success,
        int latencyMs,
        String errorMessage
) {
}
