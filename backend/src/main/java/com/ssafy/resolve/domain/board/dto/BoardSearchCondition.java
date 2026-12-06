package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글 목록 검색 조건 (MyBatis 파라미터).
 * keyword 는 제목 · 본문에서 검색한다.
 */
public record BoardSearchCondition(
        String boardType,
        Long problemId,
        String keyword,
        int size,
        long offset
) {
}
