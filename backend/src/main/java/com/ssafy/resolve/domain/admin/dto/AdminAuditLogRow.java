package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** admin_action_log 조회 행. detail 은 JSON 문자열 그대로 읽고 서비스에서 객체로 바꾼다. */
public record AdminAuditLogRow(
        Long logId,
        Long adminId,
        String adminNickname,
        String actionType,
        String targetType,
        Long targetId,
        String detail,
        LocalDateTime createdAt
) {
}
