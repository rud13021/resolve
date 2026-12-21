package com.ssafy.resolve.domain.admin.dto;

/** admin_action_log 저장용. detail 은 JSON 문자열 (사유 · 변경 전후 요약만, 본문 원문은 담지 않는다) */
public record AdminActionLog(
        Long adminId,
        String actionType,
        String targetType,
        Long targetId,
        String detail
) {
}
