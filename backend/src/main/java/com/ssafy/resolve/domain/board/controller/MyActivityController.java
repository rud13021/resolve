package com.ssafy.resolve.domain.board.controller;

import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.MyActivitySummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyBoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyCommentResponse;
import com.ssafy.resolve.domain.board.service.MyActivityService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "커뮤니티 - 내 활동", description = "마이페이지의 내가 쓴 글 · 댓글 · 활동 수")
@RestController
@RequiredArgsConstructor
public class MyActivityController {

    private final MyActivityService myActivityService;

    @Operation(summary = "내가 쓴 글",
            description = "최신순. 관리자가 숨긴 글도 포함하고 hidden = true 로 표시합니다(숨긴 글은 상세가 404). "
                    + "commentCount 는 숨긴 댓글 제외, likeCount 는 탈퇴 회원의 좋아요 제외(일반 목록과 같음). "
                    + "page 는 0부터, size 최대 100.")
    @GetMapping("/api/members/me/boards")
    public ApiResponse<PageResponse<MyBoardSummaryResponse>> getMyBoards(
            @LoginMember Long memberId,
            @Parameter(description = "QUESTION | SOLUTION | FREE (생략 시 전체)") @RequestParam(required = false) BoardType boardType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(myActivityService.getMyBoards(memberId, boardType, page, size));
    }

    @Operation(summary = "내가 쓴 댓글",
            description = "최신순. 관리자가 숨긴 댓글은 hidden = true 와 안내 문구로, 원글이 숨겨졌으면 boardHidden = true 와 "
                    + "boardId · boardTitle = null 로 내려갑니다. page 는 0부터, size 최대 100.")
    @GetMapping("/api/members/me/comments")
    public ApiResponse<PageResponse<MyCommentResponse>> getMyComments(
            @LoginMember Long memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(myActivityService.getMyComments(memberId, page, size));
    }

    @Operation(summary = "내 활동 수",
            description = "boardCount · commentCount 는 내 글 · 댓글 목록의 totalElements 와 같습니다(숨긴 것 포함). "
                    + "receivedLikeCount 는 내 글 전체가 받은 좋아요 합(탈퇴 회원 제외), "
                    + "likedBoardCount 는 내가 좋아요한 글 수(숨긴 글 제외, /api/members/me/likes 와 같음).")
    @GetMapping("/api/members/me/activity-summary")
    public ApiResponse<MyActivitySummaryResponse> getSummary(@LoginMember Long memberId) {
        return ApiResponse.ok(myActivityService.getSummary(memberId));
    }
}
