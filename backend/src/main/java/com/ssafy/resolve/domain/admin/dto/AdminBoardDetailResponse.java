package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 게시글 상세 (F1322). 숨긴 글도 조회하며 조회수를 올리지 않는다.
 * comments 는 숨긴 댓글도 원래 내용 그대로 담는다. (작성 순)
 */
public record AdminBoardDetailResponse(
        Long boardId,
        String boardType,
        String title,
        String content,
        WriterResponse writer,
        Long problemId,
        int viewCount,
        boolean hidden,
        boolean notice,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<AdminCommentResponse> comments
) {
}
