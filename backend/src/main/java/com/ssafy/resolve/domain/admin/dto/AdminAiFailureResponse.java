package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** AI 호출 실패 한 건 (F1329). 회원 정보 · 요청 내용은 담지 않는다. usedModel 은 실패하면 보통 null */
public record AdminAiFailureResponse(
        Long callId,
        LocalDateTime calledAt,
        String callType,
        String usedModel,
        int latencyMs,
        String errorMessage
) {
}
