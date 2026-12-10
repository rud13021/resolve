package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

public record CommentResponse(
        Long commentId,
        Long boardId,
        String content,
        WriterResponse writer,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        /** 관리자가 숨긴 댓글이면 true (이때 content 는 "관리자에 의해 숨겨진 댓글입니다.") */
        boolean hidden
) {
}
