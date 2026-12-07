package com.ssafy.resolve.domain.study.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ProblemSubmitRequest(
        @NotNull(message = "문제 ID는 필수입니다.") Long problemId,
        Long logId,
        @NotBlank(message = "제출 답안을 입력해 주세요.") String submittedAnswer,
        Integer solvedSeconds,
        Boolean addToWrongNote
) {
}