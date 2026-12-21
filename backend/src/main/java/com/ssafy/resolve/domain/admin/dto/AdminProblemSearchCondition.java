package com.ssafy.resolve.domain.admin.dto;

/** 관리자 문제 목록 검색 조건 (F1320). null 이면 거르지 않는다. keyword 는 문제 코드 · 본문에서 찾는다. */
public record AdminProblemSearchCondition(
        String school,
        String grade,
        String category,
        String difficulty,
        String problemType,
        Integer conceptId,
        Boolean active,
        Boolean reported,
        String keyword,
        int size,
        long offset
) {
}
