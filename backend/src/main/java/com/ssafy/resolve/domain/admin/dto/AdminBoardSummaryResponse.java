package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;

/** 관리자 게시글 목록의 한 줄 (F1319). commentCount 는 숨긴 댓글도 센다. */
public record AdminBoardSummaryResponse(
        Long boardId,
        String boardType,
        String title,
        WriterResponse writer,
        int viewCount,
        int commentCount,
        boolean hidden,
        boolean notice,
        LocalDateTime createdAt
) {
}
