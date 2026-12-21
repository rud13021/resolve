package com.ssafy.resolve.domain.admin.dto;

/** 회원 수 집계 (F1321). total 은 탈퇴 회원을 포함한 전체, active · suspended 는 그 상태인 회원 수 */
public record AdminMemberCounts(long total, long active, long suspended) {
}
