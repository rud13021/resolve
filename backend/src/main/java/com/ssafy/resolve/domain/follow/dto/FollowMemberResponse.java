package com.ssafy.resolve.domain.follow.dto;

import java.time.LocalDateTime;

/**
 * 팔로잉 / 팔로워 목록의 회원 1명.
 * followedByMe: 로그인한 내가 이 회원을 팔로우 중인지 (팔로우 버튼 표시용). 비로그인이거나 본인이면 false
 * followsMe: 이 회원이 로그인한 나를 팔로우 중인지 ("나를 팔로우함" 배지, followedByMe 와 함께 true 면 맞팔로우). 비로그인이거나 본인이면 false
 * followedAt: 팔로우 관계가 생긴 시각
 */
public record FollowMemberResponse(
        Long memberId,
        String nickname,
        String schoolLevel,
        String grade,
        boolean followedByMe,
        boolean followsMe,
        LocalDateTime followedAt
) {
}
