package com.ssafy.resolve.domain.follow.dto;

import com.ssafy.resolve.global.common.PageResponse;

/**
 * 팔로우 목록 응답. type 은 요청한 목록 종류(following / follower),
 * followingCount · followerCount 는 화면 상단 숫자 표시용(목록 대상 회원 기준, 탈퇴 회원 제외)이고,
 * members 는 요청한 종류의 회원 목록 한 페이지다. (최근 팔로우 순)
 */
public record FollowListResponse(
        String type,
        long followingCount,
        long followerCount,
        PageResponse<FollowMemberResponse> members
) {
}
