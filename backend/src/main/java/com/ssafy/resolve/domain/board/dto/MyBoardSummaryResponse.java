package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/**
 * 내가 쓴 글 목록의 1건. 일반 목록 항목(BoardSummaryResponse)과 같은 필드에 hidden 을 더했다.
 * 일반 목록은 숨긴 글을 빼므로 hidden 이 필요 없지만, 내 글 목록은 숨긴 글도 보여 주고 "관리자가 숨긴 글" 로 표시한다.
 * (숨긴 글은 상세 API 가 404 라 프론트는 링크를 걸지 않는다)
 * likeCount 는 탈퇴 회원의 좋아요를 뺀 수, commentCount 는 숨긴 댓글을 뺀 수 (일반 목록과 같다)
 */
public record MyBoardSummaryResponse(
        Long boardId,
        String boardType,
        String title,
        Long problemId,
        WriterResponse writer,
        int viewCount,
        int commentCount,
        int likeCount,
        LocalDateTime createdAt,
        boolean hidden
) {
}
