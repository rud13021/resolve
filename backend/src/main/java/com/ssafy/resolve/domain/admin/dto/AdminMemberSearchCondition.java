package com.ssafy.resolve.domain.admin.dto;

/**
 * 관리자 회원 목록 검색 조건 (MyBatis 파라미터).
 * keyword 는 이메일 · 아이디 · 닉네임 부분 일치. status · provider · role 은 null 이면 거르지 않는다.
 */
public record AdminMemberSearchCondition(
        String keyword,
        String status,
        String provider,
        String role,
        int size,
        long offset
) {
}
