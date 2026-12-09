package com.ssafy.resolve.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 탈퇴한 Google 계정 복구. Google 버튼이 돌려준 ID 토큰과, 가입한 이메일로 받은 인증번호를 보낸다.
 * (인증번호는 POST /api/auth/google/restore/send-code 로 받는다)
 */
public record GoogleRestoreRequest(
        @NotBlank(message = "Google 인증 정보가 없습니다. 다시 시도해 주세요.")
        String idToken,

        @NotBlank(message = "인증번호를 입력해 주세요.")
        @Pattern(regexp = RestoreRequest.CODE_REGEX, message = RestoreRequest.CODE_MESSAGE)
        String code
) {
}
