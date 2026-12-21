package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotNull;

/** 문제 활성 / 비활성 요청 (F1320) */
public record AdminProblemActiveRequest(
        @NotNull(message = "활성 여부(active)를 입력해 주세요.")
        Boolean active
) {
}
