package com.ssafy.resolve.domain.auth.dto;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.global.validation.ValidPassword;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 회원가입 요청 (F1306). loginId 는 이메일 대신 로그인에 쓸 수 있는 아이디다. dailyGoalCount 를 보내지 않으면 5 로 저장한다.
 * termsAgreed 는 이용약관 · 개인정보 수집 동의 여부로, true 여야 가입된다. (동의 여부만 검증하고 저장하지는 않는다)
 */
public record SignupRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요.")
        String email,

        @NotBlank(message = "아이디를 입력해 주세요.")
        @Pattern(regexp = Member.LOGIN_ID_REGEX, message = Member.LOGIN_ID_MESSAGE)
        String loginId,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        @ValidPassword
        String password,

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

        // null(누락)은 @NotNull, false 는 @AssertTrue 가 잡는다. (@AssertTrue 는 null 을 통과시키므로 위반은 항상 하나)
        @NotNull(message = "이용약관과 개인정보 수집에 동의해 주세요.")
        @AssertTrue(message = "이용약관과 개인정보 수집에 동의해 주세요.")
        Boolean termsAgreed
) {
}
