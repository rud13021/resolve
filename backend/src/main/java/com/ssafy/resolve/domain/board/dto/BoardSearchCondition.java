package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글 목록 검색 조건 (MyBatis 파라미터).
 * keyword 는 제목 · 본문에서 검색한다.
 * followerId 가 있으면 그 회원이 팔로우하는 (활성) 회원의 글만 조회한다. (팔로잉 피드, 없으면 null)
 */
public record BoardSearchCondition(
        String boardType,
        Long problemId,
        String keyword,
        Long followerId,
        int size,
        long offset
) {
}
