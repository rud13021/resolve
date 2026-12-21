package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;

/** 관리자 게시글 상세의 댓글 1개 (F1322). 숨긴 댓글도 원래 내용 그대로 내려간다. */
public record AdminCommentResponse(
        Long commentId,
        String content,
        WriterResponse writer,
        boolean hidden,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
