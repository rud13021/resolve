package com.ssafy.resolve.domain.follow.dto;

import java.util.List;

/**
 * 팔로우 목록 응답. type 은 요청한 목록 종류(following / follower),
 * followingCount · followerCount 는 프로필 상단 숫자 표시용이다.
 */
public record FollowListResponse(
        String type,
        long followingCount,
        long followerCount,
        List<FollowMemberResponse> members
) {
}
