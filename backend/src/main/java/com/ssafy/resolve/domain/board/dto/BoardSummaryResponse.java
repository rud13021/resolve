package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/** 게시글 목록의 1건 (본문 제외) */
public record BoardSummaryResponse(
        Long boardId,
        String boardType,
        String title,
        Long problemId,
        WriterResponse writer,
        int viewCount,
        int commentCount,
        LocalDateTime createdAt
) {
}
