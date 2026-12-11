package com.ssafy.resolve.domain.board.dto;

import java.time.LocalDateTime;

/**
 * 댓글 1개.
 * writerFollowedByMe: 로그인한 내가 댓글 작성자를 팔로우 중인지 (작성자 옆 팔로우 버튼용).
 * 비로그인 · 내 댓글 · 탈퇴한 작성자면 false
 */
public record CommentResponse(
        Long commentId,
        Long boardId,
        String content,
        WriterResponse writer,
        boolean writerFollowedByMe,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        /** 관리자가 숨긴 댓글이면 true (이때 content 는 "관리자에 의해 숨겨진 댓글입니다.") */
        boolean hidden
) {
}
