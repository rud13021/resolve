package com.ssafy.resolve.domain.admin.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDateTime;

/**
 * 관리자 활동 로그 (F1330). adminNickname 은 관리자가 지워졌으면 null.
 * detail 예: { "reason": "...", "writerId": 12, "title": "..." }, { "changedFields": ["answer"], "answer": { "before": "①", "after": "②" } }
 */
public record AdminAuditLogResponse(
        Long logId,
        Long adminId,
        String adminNickname,
        String actionType,
        String targetType,
        Long targetId,
        JsonNode detail,
        LocalDateTime createdAt
) {
}
