package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 문제 오류 신고 처리 요청 (F1326). RESOLVED: 확인 · 수정함, REJECTED: 오류 아님 */
public record AdminProblemReportHandleRequest(
        @NotNull(message = "처리 상태를 선택해 주세요.")
        @Pattern(regexp = "RESOLVED|REJECTED", message = "처리 상태는 RESOLVED 또는 REJECTED 만 가능합니다.")
        String status
) {
}
