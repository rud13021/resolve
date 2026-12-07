package com.ssafy.resolve.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record DiagnosticSubmitRequest(
        @NotEmpty(message = "진단 답안 목록이 비어 있습니다.")
        @Valid List<AnswerItem> items
) {
    public record AnswerItem(
            @NotNull(message = "문제 ID는 필수입니다.") Long problemId,
            @NotBlank(message = "제출 답안을 입력해 주세요.") String submittedAnswer,
            Integer solvedSeconds
    ) {
    }
}