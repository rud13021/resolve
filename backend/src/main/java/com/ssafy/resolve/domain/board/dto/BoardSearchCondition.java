package com.ssafy.resolve.domain.board.dto;

/**
 * 게시글 목록 검색 조건 (MyBatis 파라미터).
 * keyword 는 제목 · 본문에서 검색한다.
 * followerId 가 있으면 그 회원이 팔로우하는 (활성) 회원의 글만 조회한다. (팔로잉 피드, 없으면 null)
 * sort 는 BoardSort 의 값(latest | likes). 어느 정렬이든 공지가 맨 위에 온다.
 */
public record BoardSearchCondition(
        String boardType,
        Long problemId,
        String keyword,
        Long followerId,
        String sort,
        int size,
        long offset
) {
}
