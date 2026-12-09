package com.ssafy.resolve.domain.member.dto;

import java.time.LocalDateTime;

/**
 * 내 프로필 · 학습 목표 응답 (F1307). 비밀번호는 절대 포함하지 않는다.
 * loginId: 로그인 아이디. Google 가입 회원 · 아이디 도입 전 가입 회원은 null.
 * provider: 가입 방식 (LOCAL / GOOGLE). GOOGLE 이면 비밀번호가 없어 화면에서 비밀번호 변경을 숨긴다.
 */
public record MemberResponse(
        Long memberId,
        String email,
        String loginId,
        String name,
        String nickname,
        String schoolLevel,
        String grade,
        String targetLevel,
        Integer dailyGoalCount,
        String role,
        String provider,
        LocalDateTime createdAt
) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getMemberId(),
                member.getEmail(),
                member.getLoginId(),
                member.getName(),
                member.getNickname(),
                member.getSchoolLevel(),
                member.getGrade(),
                member.getTargetLevel(),
                member.getDailyGoalCount(),
                member.getRole(),
                member.getProvider(),
                member.getCreatedAt());
    }
}
