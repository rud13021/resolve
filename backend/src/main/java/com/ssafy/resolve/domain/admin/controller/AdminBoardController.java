package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminBoardHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminCommentHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminHiddenRequest;
import com.ssafy.resolve.domain.admin.service.AdminBoardService;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. 작성자와 관계없이 숨김 · 삭제한다. */
@Tag(name = "관리자 - 커뮤니티", description = "게시글 · 댓글 숨김 / 강제 삭제 (F1319)")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminBoardController {

    private final AdminBoardService adminBoardService;

    @Operation(summary = "게시글 목록 (숨김 포함)", description = "F1319 · 최신순. keyword 는 제목 · 본문에서 검색합니다. page 는 0부터")
    @GetMapping("/boards")
    public ApiResponse<PageResponse<AdminBoardSummaryResponse>> getBoards(
            @Parameter(description = "QUESTION | SOLUTION | FREE") @RequestParam(required = false) BoardType boardType,
            @Parameter(description = "true: 숨긴 글만, false: 보이는 글만, 생략: 전체") @RequestParam(required = false) Boolean hidden,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminBoardService.getBoards(boardType, hidden, memberId, keyword, page, size));
    }

    @Operation(summary = "게시글 숨김 / 숨김 해제", description = "F1319 · 숨긴 글은 일반 목록 · 상세에서 보이지 않습니다.")
    @PatchMapping("/boards/{boardId}/hidden")
    public ApiResponse<AdminBoardHiddenResponse> setBoardHidden(@PathVariable Long boardId,
                                                                @Valid @RequestBody AdminHiddenRequest request) {
        return ApiResponse.ok(adminBoardService.setBoardHidden(boardId, request.hidden()));
    }

    @Operation(summary = "게시글 강제 삭제", description = "F1319 · 댓글도 함께 삭제되며 복구할 수 없습니다.")
    @DeleteMapping("/boards/{boardId}")
    public ApiResponse<Void> deleteBoard(@PathVariable Long boardId) {
        adminBoardService.deleteBoard(boardId);
        return ApiResponse.ok();
    }

    @Operation(summary = "댓글 숨김 / 숨김 해제", description = "F1319 · 숨긴 댓글은 \"관리자에 의해 숨겨진 댓글입니다.\" 로 표시됩니다.")
    @PatchMapping("/comments/{commentId}/hidden")
    public ApiResponse<AdminCommentHiddenResponse> setCommentHidden(@PathVariable Long commentId,
                                                                    @Valid @RequestBody AdminHiddenRequest request) {
        return ApiResponse.ok(adminBoardService.setCommentHidden(commentId, request.hidden()));
    }

    @Operation(summary = "댓글 강제 삭제", description = "F1319 · 복구할 수 없습니다.")
    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@PathVariable Long commentId) {
        adminBoardService.deleteComment(commentId);
        return ApiResponse.ok();
    }
}
