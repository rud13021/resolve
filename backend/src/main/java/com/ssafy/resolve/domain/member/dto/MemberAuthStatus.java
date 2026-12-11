package com.ssafy.resolve.domain.member.dto;

/**
 * JWT 필터가 요청마다 DB 에서 확인하는 회원 상태 · 역할. (MyBatis 결과)
 * 권한은 토큰의 role 이 아니라 이 role 로 만든다. 관리자 권한을 회수하면 기존 토큰에도 바로 반영된다.
 */
public record MemberAuthStatus(String status, String role) {
}
