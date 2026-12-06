package com.ssafy.resolve.domain.follow.controller;

import com.ssafy.resolve.domain.follow.dto.FollowListResponse;
import com.ssafy.resolve.domain.follow.dto.FollowType;
import com.ssafy.resolve.domain.follow.service.FollowService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "팔로우", description = "회원 팔로우 · 언팔로우 · 목록 (F1311)")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class FollowController {

    private final FollowService followService;

    @Operation(summary = "팔로우", description = "F1311 · 자기 자신, 이미 팔로우한 회원, 탈퇴 회원은 팔로우할 수 없습니다.")
    @PostMapping("/{targetId}/follow")
    public ApiResponse<Void> follow(@LoginMember Long memberId, @PathVariable Long targetId) {
        followService.follow(memberId, targetId);
        return ApiResponse.ok(null, "팔로우했습니다.");
    }

    @Operation(summary = "팔로우 취소", description = "F1311")
    @DeleteMapping("/{targetId}/follow")
    public ApiResponse<Void> unfollow(@LoginMember Long memberId, @PathVariable Long targetId) {
        followService.unfollow(memberId, targetId);
        return ApiResponse.ok(null, "팔로우를 취소했습니다.");
    }

    @Operation(summary = "내 팔로잉 / 팔로워 목록", description = "F1311 · 최근 팔로우 순으로 정렬됩니다.")
    @GetMapping("/me/follows")
    public ApiResponse<FollowListResponse> getMyFollows(
            @LoginMember Long memberId,
            @Parameter(description = "following(내가 팔로우하는 회원) | follower(나를 팔로우하는 회원)")
            @RequestParam(defaultValue = "following") String type) {
        return ApiResponse.ok(followService.getMyFollows(memberId, FollowType.from(type)));
    }
}
