package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 게시글 상세 — 태그된 문제 요약(없으면 null)과 댓글 목록을 함께 내려준다.
 * writerFollowedByMe: 로그인한 내가 작성자를 팔로우 중인지. 비로그인 · 내 글 · 탈퇴한 작성자면 false
 * likeCount: 탈퇴 회원의 좋아요를 뺀 수 · likedByMe: 로그인한 내가 좋아요를 눌렀는지 (비로그인이면 false)
 */
public record BoardDetailResponse(
        Long boardId,
        String boardType,
        String title,
        String content,
        WriterResponse writer,
        boolean writerFollowedByMe,
        int viewCount,
        int likeCount,
        boolean likedByMe,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        ProblemSummaryResponse problem,
        List<CommentResponse> comments
) {
}
