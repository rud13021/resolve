package com.ssafy.resolve.domain.board.controller;

import com.ssafy.resolve.domain.board.dto.CommentRequest;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import com.ssafy.resolve.domain.board.service.CommentService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "커뮤니티 - 댓글", description = "게시글 댓글 (F1315)")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @Operation(summary = "댓글 목록",
            description = "F1315 · 작성 순으로 반환합니다. writerFollowedByMe 는 로그인한 회원 기준입니다(비로그인이면 false).")
    @GetMapping("/boards/{boardId}/comments")
    public ApiResponse<List<CommentResponse>> getComments(@PathVariable Long boardId,
                                                          @LoginMember(required = false) Long loginMemberId) {
        return ApiResponse.ok(commentService.getComments(boardId, loginMemberId));
    }

    @Operation(summary = "댓글 작성", description = "F1315")
    @PostMapping("/boards/{boardId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentResponse> createComment(@LoginMember Long memberId, @PathVariable Long boardId,
                                                      @Valid @RequestBody CommentRequest request) {
        return ApiResponse.ok(commentService.createComment(memberId, boardId, request), "댓글이 등록되었습니다.");
    }

    @Operation(summary = "댓글 수정", description = "F1315 · 작성자 본인만 수정할 수 있습니다. (아니면 403)")
    @PutMapping("/comments/{commentId}")
    public ApiResponse<CommentResponse> updateComment(@LoginMember Long memberId, @PathVariable Long commentId,
                                                      @Valid @RequestBody CommentRequest request) {
        return ApiResponse.ok(commentService.updateComment(memberId, commentId, request), "댓글이 수정되었습니다.");
    }

    @Operation(summary = "댓글 삭제", description = "F1315 · 작성자 본인만 삭제할 수 있습니다.")
    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@LoginMember Long memberId, @PathVariable Long commentId) {
        commentService.deleteComment(memberId, commentId);
        return ApiResponse.ok(null, "댓글이 삭제되었습니다.");
    }
}
