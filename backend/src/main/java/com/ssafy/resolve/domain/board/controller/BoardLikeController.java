package com.ssafy.resolve.domain.board.controller;

import com.ssafy.resolve.domain.board.dto.BoardLikeResponse;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.service.BoardLikeService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "커뮤니티 - 게시글 좋아요", description = "게시글 좋아요 · 취소 · 내가 좋아요한 글 (F1314)")
@RestController
@RequiredArgsConstructor
public class BoardLikeController {

    private final BoardLikeService boardLikeService;

    @Operation(summary = "게시글 좋아요",
            description = "F1314 · 내 글에도 누를 수 있습니다. 이미 눌렀으면 409(ALREADY_LIKED), 숨긴 글 · 없는 글은 404. "
                    + "likeCount 는 저장 후 다시 센 값(탈퇴 회원 제외)입니다.")
    @PostMapping("/api/boards/{boardId}/like")
    public ApiResponse<BoardLikeResponse> like(@LoginMember Long memberId, @PathVariable Long boardId) {
        return ApiResponse.ok(boardLikeService.like(memberId, boardId));
    }

    @Operation(summary = "게시글 좋아요 취소",
            description = "F1314 · 누르지 않았으면 404(LIKE_NOT_FOUND), 숨긴 글 · 없는 글은 404(BOARD_NOT_FOUND).")
    @DeleteMapping("/api/boards/{boardId}/like")
    public ApiResponse<BoardLikeResponse> unlike(@LoginMember Long memberId, @PathVariable Long boardId) {
        return ApiResponse.ok(boardLikeService.unlike(memberId, boardId));
    }

    @Operation(summary = "내가 좋아요한 글",
            description = "F1314 · 좋아요한 최근순. 관리자가 숨긴 글은 빠집니다. page 는 0부터 시작합니다.")
    @GetMapping("/api/members/me/likes")
    public ApiResponse<PageResponse<BoardSummaryResponse>> getMyLikedBoards(
            @LoginMember Long memberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(boardLikeService.getMyLikedBoards(memberId, page, size));
    }
}
