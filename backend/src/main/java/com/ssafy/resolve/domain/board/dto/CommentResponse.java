package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

public record CommentResponse(
        Long commentId,
        Long boardId,
        String content,
        WriterResponse writer,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
