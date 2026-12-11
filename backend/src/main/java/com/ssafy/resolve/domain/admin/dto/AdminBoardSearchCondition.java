package com.ssafy.resolve.domain.admin.dto;

/**
 * 관리자 게시글 목록 검색 조건 (MyBatis 파라미터). 숨긴 글도 포함한다.
 * hidden 이 null 이면 숨김 여부로 거르지 않는다. keyword 는 제목 · 본문에서 검색한다.
 */
public record AdminBoardSearchCondition(
        String boardType,
        Boolean hidden,
        Long memberId,
        String keyword,
        int size,
        long offset
) {
}
