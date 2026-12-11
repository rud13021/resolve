package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 회원 정지 / 해제 요청 (F1318).
 * status 는 SUSPENDED(정지) 또는 ACTIVE(해제)만 받는다. 정지할 때 reason 은 필수(1~200자, 앞뒤 공백 제외)이고, 해제할 때는 무시한다.
 */
public record AdminMemberStatusRequest(
        @NotBlank(message = "바꿀 상태를 입력해 주세요.")
        String status,

        @Size(max = 200, message = "정지 사유는 200자 이하로 입력해 주세요.")
        String reason
) {
}
