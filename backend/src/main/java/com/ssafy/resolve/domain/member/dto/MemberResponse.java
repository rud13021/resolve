package com.ssafy.resolve.domain.member.dto;

import java.time.LocalDateTime;

/**
 * 내 프로필 · 학습 목표 응답 (F1307). 비밀번호는 절대 포함하지 않는다.
 */
public record MemberResponse(
        Long memberId,
        String email,
        String name,
        String nickname,
        String schoolLevel,
        String grade,
        String targetLevel,
        Integer dailyGoalCount,
        String role,
        LocalDateTime createdAt
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getMemberId(),
                member.getEmail(),
                member.getName(),
                member.getNickname(),
                member.getSchoolLevel(),
                member.getGrade(),
                member.getTargetLevel(),
                member.getDailyGoalCount(),
                member.getRole(),
                member.getCreatedAt());
    }
}
