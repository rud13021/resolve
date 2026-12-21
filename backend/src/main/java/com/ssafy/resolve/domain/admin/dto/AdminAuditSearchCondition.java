package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** 관리자 활동 로그 검색 조건. null 이면 거르지 않는다. 기간은 [from, to) */
public record AdminAuditSearchCondition(
        Long adminId,
        String actionType,
        String targetType,
        Long targetId,
        LocalDateTime from,
        LocalDateTime to,
        int size,
        long offset
) {
}
