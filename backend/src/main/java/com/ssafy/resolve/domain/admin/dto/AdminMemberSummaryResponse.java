package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;

/** 관리자 회원 목록의 한 줄 (F1318). 비밀번호는 조회하지 않는다. */
public record AdminMemberSummaryResponse(
        Long memberId,
        String email,
        String loginId,
        String nickname,
        String name,
        String provider,
        String role,
        String status,
        LocalDateTime createdAt
) {
}
