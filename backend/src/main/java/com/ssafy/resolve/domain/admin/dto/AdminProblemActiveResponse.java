package com.ssafy.resolve.domain.admin.dto;

/** 문제 활성 / 비활성 결과 (F1320) */
public record AdminProblemActiveResponse(Long problemId, boolean active) {
}
