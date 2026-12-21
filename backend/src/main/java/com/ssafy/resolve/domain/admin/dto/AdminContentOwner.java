package com.ssafy.resolve.domain.admin.dto;

/** 활동 로그 detail 용 글 · 댓글 요약: 작성자 ID, 글 ID, 글 제목 (댓글 본문은 담지 않는다) */
public record AdminContentOwner(
        Long writerId,
        Long boardId,
        String title
) {
}
