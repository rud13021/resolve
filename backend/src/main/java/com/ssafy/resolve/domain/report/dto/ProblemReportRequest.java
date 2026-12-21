package com.ssafy.resolve.domain.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 문제 오류 신고 요청 (F1325). 어떤 부분이 틀렸는지 1~500자 */
public record ProblemReportRequest(
        @NotBlank(message = "오류 내용을 입력해 주세요.")
        @Size(max = 500, message = "오류 내용은 500자 이하로 입력해 주세요.")
        String reason
) {
}
