package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글 좋아요 · 취소 결과. likeCount 는 저장 후 다시 센 값(탈퇴 회원 제외)이라 화면이 이 값으로 맞춘다.
 */
public record BoardLikeResponse(
        boolean liked,
        int likeCount
) {
}
