package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/**
 * 대시보드 최근 활동 (F1331). type 이 SIGNUP 이면 가입한 회원(memberId · nickname),
 * ADMIN_ACTION 이면 처리한 관리자(memberId · nickname)와 actionType · targetType · targetId.
 */
public record AdminActivityResponse(
        String type,
        LocalDateTime occurredAt,
        Long memberId,
        String nickname,
        String actionType,
        String targetType,
        Long targetId
) {
}
