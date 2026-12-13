package com.ssafy.resolve.domain.member.dto;

/**
 * 다른 회원의 공개 프로필. 이메일 · 실명 등 개인정보는 포함하지 않는다.
 * followedByMe: 로그인한 내가 이 회원을 팔로우 중인지 (로그인하지 않았으면 false)
 * followsMe: 이 회원이 로그인한 나를 팔로우 중인지 (로그인하지 않았거나 내 프로필이면 false)
 * me: 내 프로필인지 (팔로우 버튼 대신 "마이페이지" 를 보여줄 때 사용)
 */
public record MemberProfileResponse(
        Long memberId,
        String nickname,
        String schoolLevel,
        String grade,
        String targetLevel,
        long followingCount,
        long followerCount,
        boolean followedByMe,
        boolean followsMe,
        boolean me
) {
}
