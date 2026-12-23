package com.ssafy.resolve.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 이메일로 받은 인증번호 확인 (회원가입 · 비밀번호 찾기) */
public record EmailCodeVerifyRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        String email,

        @NotBlank(message = "인증번호를 입력해 주세요.")
        @Pattern(regexp = RestoreRequest.CODE_REGEX, message = RestoreRequest.CODE_MESSAGE)
        String code
) {
}
