package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/** 내가 쓴 댓글 조회 결과 (매퍼 → 서비스에서 숨김 규칙을 적용해 MyCommentResponse 로 바꾼다) */
public record MyCommentRow(
        Long commentId,
        String content,
        boolean hidden,
        LocalDateTime createdAt,
        Long boardId,
        String boardTitle,
        boolean boardHidden
) {
}
