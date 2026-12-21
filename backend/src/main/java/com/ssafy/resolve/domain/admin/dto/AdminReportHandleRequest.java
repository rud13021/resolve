package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 신고 처리 요청 (F1324). 같은 대상의 대기 중 신고를 한꺼번에 처리한다.
 * - RESOLVE: hideTarget 이면 대상을 숨기고, suspendWriter 면 작성자를 정지한다 (이때 suspendReason 필수).
 * - REJECT: restoreTarget 이면 숨겨진 대상(자동 숨김 등)을 다시 보이게 한다.
 * 처리 방식과 맞지 않는 옵션(REJECT 의 hideTarget 등)은 무시한다.
 */
public record AdminReportHandleRequest(
        @NotNull(message = "처리 방식을 선택해 주세요.")
        AdminReportAction action,

        boolean hideTarget,

        boolean suspendWriter,

        @Size(max = 200, message = "정지 사유는 200자 이하로 입력해 주세요.")
        String suspendReason,

        boolean restoreTarget
) {
}
