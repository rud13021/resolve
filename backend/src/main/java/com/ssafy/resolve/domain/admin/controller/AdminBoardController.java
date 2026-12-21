package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminBoardDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardNoticeResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminCommentHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminHiddenRequest;
import com.ssafy.resolve.domain.admin.dto.AdminNoticeRequest;
import com.ssafy.resolve.domain.admin.service.AdminBoardService;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과시킨다. 작성자와 관계없이 숨김 · 삭제한다. */
@Tag(name = "관리자 - 커뮤니티", description = "게시글 · 댓글 숨김 / 강제 삭제 · 공지 (F1319, F1322)")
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

    @Operation(summary = "게시글 상세 (숨김 포함)",
            description = "F1322 · 숨긴 글 · 숨긴 댓글도 원래 내용으로 보여 줍니다. 조회수를 올리지 않습니다.")
    @GetMapping("/boards/{boardId}")
    public ApiResponse<AdminBoardDetailResponse> getBoard(@PathVariable Long boardId) {
        return ApiResponse.ok(adminBoardService.getBoard(boardId));
    }

    @Operation(summary = "공지글 작성", description = "F1319 · 본문은 일반 글쓰기와 같습니다. 공지로 고정된 글의 boardId 를 반환합니다.")
    @PostMapping("/boards/notice")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> createNotice(@LoginMember Long adminId,
                                                       @Valid @RequestBody BoardRequest request) {
        Long boardId = adminBoardService.createNotice(adminId, request);
        return ApiResponse.ok(Map.of("boardId", boardId), "공지글이 등록되었습니다.");
    }

    @Operation(summary = "공지 고정 / 해제", description = "F1319 · 공지는 일반 게시글 목록 첫 페이지 상단에 고정됩니다.")
    @PatchMapping("/boards/{boardId}/notice")
    public ApiResponse<AdminBoardNoticeResponse> setBoardNotice(@LoginMember Long adminId, @PathVariable Long boardId,
                                                                @Valid @RequestBody AdminNoticeRequest request) {
        return ApiResponse.ok(adminBoardService.setBoardNotice(adminId, boardId, request.notice()));
    }

    @Operation(summary = "게시글 숨김 / 숨김 해제", description = "F1319 · 숨긴 글은 일반 목록 · 상세에서 보이지 않습니다.")
    @PatchMapping("/boards/{boardId}/hidden")
    public ApiResponse<AdminBoardHiddenResponse> setBoardHidden(@LoginMember Long adminId, @PathVariable Long boardId,
                                                                @Valid @RequestBody AdminHiddenRequest request) {
        return ApiResponse.ok(adminBoardService.setBoardHidden(adminId, boardId, request.hidden()));
    }

    @Operation(summary = "게시글 강제 삭제", description = "F1319 · 댓글도 함께 삭제되며 복구할 수 없습니다.")
    @DeleteMapping("/boards/{boardId}")
    public ApiResponse<Void> deleteBoard(@LoginMember Long adminId, @PathVariable Long boardId) {
        adminBoardService.deleteBoard(adminId, boardId);
        return ApiResponse.ok();
    }

    @Operation(summary = "댓글 숨김 / 숨김 해제", description = "F1319 · 숨긴 댓글은 \"관리자에 의해 숨겨진 댓글입니다.\" 로 표시됩니다.")
    @PatchMapping("/comments/{commentId}/hidden")
    public ApiResponse<AdminCommentHiddenResponse> setCommentHidden(@LoginMember Long adminId,
                                                                    @PathVariable Long commentId,
                                                                    @Valid @RequestBody AdminHiddenRequest request) {
        return ApiResponse.ok(adminBoardService.setCommentHidden(adminId, commentId, request.hidden()));
    }

    @Operation(summary = "댓글 강제 삭제", description = "F1319 · 복구할 수 없습니다.")
    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@LoginMember Long adminId, @PathVariable Long commentId) {
        adminBoardService.deleteComment(adminId, commentId);
        return ApiResponse.ok();
    }
}
