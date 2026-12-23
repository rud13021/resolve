package com.ssafy.resolve.domain.auth.dto;

import com.ssafy.resolve.global.validation.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 비밀번호 찾기 마지막 단계: 새 비밀번호 설정.
 * code 는 앞 단계(POST /api/auth/password-reset/verify-code)에서 확인한 인증번호를 다시 보낸다.
 * 이메일만으로 바꾸게 하면, 본인이 인증을 마친 직후 이메일만 아는 남이 비밀번호를 바꿀 수 있기 때문이다.
 */
public record PasswordResetRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요.")
        String email,

        @NotBlank(message = "인증번호를 입력해 주세요.")
        @Pattern(regexp = RestoreRequest.CODE_REGEX, message = RestoreRequest.CODE_MESSAGE)
        String code,

        @NotBlank(message = "새 비밀번호를 입력해 주세요.")
        @ValidPassword
        String newPassword
) {
}
