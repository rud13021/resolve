package com.ssafy.resolve.domain.ai.dto;

import jakarta.validation.constraints.NotNull;

public record AiTutorRequest(
        @NotNull(message = "문제 ID는 필수입니다.") Long problemId,
        Long detailId,
        String submittedAnswer,
        String studentQuestion
) {
}