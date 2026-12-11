package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/**
 * 관리자 회원 상세 (F1318): 목록 필드 + 프로필 · 활동 수 · 정지 정보. 비밀번호는 조회하지 않는다.
 * solvedCount 는 문제 풀이 기록(study_log_detail) 수, 정지 정보는 정지 중일 때만 값이 있다.
 */
public record AdminMemberDetailResponse(
        Long memberId,
        String email,
        String loginId,
        String nickname,
        String name,
        String provider,
        String role,
        String status,
        LocalDateTime createdAt,
        String schoolLevel,
        String grade,
        String targetLevel,
        Integer dailyGoalCount,
        LocalDateTime updatedAt,
        long boardCount,
        long commentCount,
        long solvedCount,
        String suspendedReason,
        LocalDateTime suspendedAt,
        Long suspendedBy
) {
}
