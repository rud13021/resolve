package com.ssafy.resolve.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 탈퇴한 이메일 · 비밀번호 계정 복구. 아이디(이메일) · 비밀번호와 함께, 가입한 이메일로 받은 인증번호를 보낸다.
 * (인증번호는 POST /api/auth/restore/send-code 로 받는다)
 */
public record RestoreRequest(
        @JsonAlias("email")
        @NotBlank(message = "이메일 또는 아이디를 입력해 주세요.")
        String identifier,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        String password,

        @NotBlank(message = "인증번호를 입력해 주세요.")
        @Pattern(regexp = CODE_REGEX, message = CODE_MESSAGE)
        String code
) {
    /** 인증번호 규칙 (프론트 constants/member.js 의 EMAIL_CODE_PATTERN 과 같은 규칙) */
    public static final String CODE_REGEX = "^\\d{6}$";
    public static final String CODE_MESSAGE = "인증번호 6자리 숫자를 입력해 주세요.";

    public LoginRequest toLoginRequest() {
        return new LoginRequest(identifier, password);
    }
}
