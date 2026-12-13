package com.ssafy.resolve.domain.member.dto;

/**
 * 회원 검색 결과 1명. 이메일 · 실명 등 개인정보는 포함하지 않는다.
 * followerCount: 이 회원의 팔로워 수 (탈퇴 회원 제외)
 * followedByMe: 로그인한 내가 이 회원을 팔로우 중인지 / followsMe: 이 회원이 나를 팔로우 중인지.
 * 비로그인이거나 본인이면 둘 다 false
 */
public record MemberSearchResponse(
        Long memberId,
        String nickname,
        String schoolLevel,
        String grade,
        long followerCount,
        boolean followedByMe,
        boolean followsMe
) {
}
