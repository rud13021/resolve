package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/**
 * 내가 쓴 댓글 1건.
 * hidden: 관리자가 숨긴 댓글이면 true (이때 content 는 원문 대신 "관리자에 의해 숨겨진 댓글입니다.")
 * boardHidden: 원글이 관리자에게 숨겨졌으면 true (이때 boardId · boardTitle 은 null — 원글 상세가 404 라 링크를 걸 수 없다)
 */
public record MyCommentResponse(
        Long commentId,
        String content,
        boolean hidden,
        LocalDateTime createdAt,
        Long boardId,
        String boardTitle,
        boolean boardHidden
) {
    /** 숨긴 댓글 자리에 보여 줄 문구 (댓글 목록 CommentMapper.commentSelect 와 같다) */
    public static final String HIDDEN_COMMENT_CONTENT = "관리자에 의해 숨겨진 댓글입니다.";

    public static MyCommentResponse from(MyCommentRow row) {
        return new MyCommentResponse(
                row.commentId(),
                row.hidden() ? HIDDEN_COMMENT_CONTENT : row.content(),
                row.hidden(),
                row.createdAt(),
                row.boardHidden() ? null : row.boardId(),
                row.boardHidden() ? null : row.boardTitle(),
                row.boardHidden());
    }
}
