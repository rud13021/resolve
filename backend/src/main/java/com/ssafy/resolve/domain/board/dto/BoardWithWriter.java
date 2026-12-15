package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/** 상세 조회용 게시글 + 작성자 (Mapper 조회 결과 → 서비스에서 BoardDetailResponse 로 조립) */
public record BoardWithWriter(
        Long boardId,
        String boardType,
        String title,
        String content,
        Long problemId,
        WriterResponse writer,
        int viewCount,
        int likeCount,
        boolean likedByMe,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
