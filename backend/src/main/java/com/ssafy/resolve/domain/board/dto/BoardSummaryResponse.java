package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/** 게시글 목록의 1건 (본문 제외). likeCount 는 탈퇴 회원의 좋아요를 뺀 수 */
public record BoardSummaryResponse(
        Long boardId,
        String boardType,
        String title,
        Long problemId,
        WriterResponse writer,
        int viewCount,
        int commentCount,
        int likeCount,
        LocalDateTime createdAt
) {
}
