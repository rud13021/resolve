package com.ssafy.resolve.domain.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Google 계정으로 회원가입. 이메일은 idToken 에서 꺼내 쓰고(요청으로 받지 않는다), 비밀번호는 없다.
 * 나머지 필드의 규칙은 SignupRequest 와 같다.
 */
public record GoogleSignupRequest(
        @NotBlank(message = "Google 인증 정보가 없습니다. 다시 시도해 주세요.")
        String idToken,

        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = 50, message = "이름은 50자 이하로 입력해 주세요.")
        String name,

        @NotBlank(message = "닉네임을 입력해 주세요.")
        @Size(min = 2, max = 20, message = "닉네임은 2~20자로 입력해 주세요.")
        String nickname,

        @NotBlank(message = "학교급을 선택해 주세요.")
        @Pattern(regexp = "^(중학교|고등학교|대학교)$", message = "학교급은 중학교 / 고등학교 / 대학교 중 하나여야 합니다.")
        String schoolLevel,

        @Size(max = 30, message = "학년은 30자 이하로 입력해 주세요.")
        String grade,

        @Size(max = 100, message = "학습 목표는 100자 이하로 입력해 주세요.")
        String targetLevel,

        @Min(value = 1, message = "일일 목표 문항 수는 1 이상이어야 합니다.")
        @Max(value = 100, message = "일일 목표 문항 수는 100 이하여야 합니다.")
        Integer dailyGoalCount,

        @NotNull(message = "이용약관과 개인정보 수집에 동의해 주세요.")
        @AssertTrue(message = "이용약관과 개인정보 수집에 동의해 주세요.")
        Boolean termsAgreed
) {
}
