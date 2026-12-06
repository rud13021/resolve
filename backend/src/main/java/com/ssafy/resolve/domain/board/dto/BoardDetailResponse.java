package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 게시글 상세 — 태그된 문제 요약(없으면 null)과 댓글 목록을 함께 내려준다. */
public record BoardDetailResponse(
        Long boardId,
        String boardType,
        String title,
        String content,
        WriterResponse writer,
        int viewCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        ProblemSummaryResponse problem,
        List<CommentResponse> comments
) {
}
