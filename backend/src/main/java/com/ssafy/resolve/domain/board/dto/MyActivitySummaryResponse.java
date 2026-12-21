package com.ssafy.resolve.domain.board.dto;

/**
 * 마이페이지 활동 수.
 * boardCount · commentCount: 내 글 · 댓글 목록의 totalElements 와 같다 (관리자가 숨긴 글 · 댓글, 숨긴 글에 단 댓글 포함)
 * receivedLikeCount: 내 글 전체(숨긴 글 포함)가 받은 좋아요 수의 합 (탈퇴 회원의 좋아요 제외, 목록의 likeCount 합과 같다)
 * likedBoardCount: 내가 좋아요한 글 수 (GET /api/members/me/likes 의 totalElements 와 같이 숨긴 글 제외)
 */
public record MyActivitySummaryResponse(
        long boardCount,
        long commentCount,
        long receivedLikeCount,
        long likedBoardCount
) {
}
