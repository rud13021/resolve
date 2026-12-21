package com.ssafy.resolve.domain.report.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 게시글 · 댓글 신고 요청 (F1323). reasonDetail 은 선택(200자 이하) */
public record ReportRequest(
        @NotNull(message = "신고 대상 종류(BOARD / COMMENT)를 입력해 주세요.")
        ReportTargetType targetType,

        @NotNull(message = "신고 대상 ID 를 입력해 주세요.")
        Long targetId,

        @NotNull(message = "신고 사유를 선택해 주세요.")
        ReportReasonType reasonType,

        @Size(max = 200, message = "상세 사유는 200자 이하로 입력해 주세요.")
        String reasonDetail
) {
}
