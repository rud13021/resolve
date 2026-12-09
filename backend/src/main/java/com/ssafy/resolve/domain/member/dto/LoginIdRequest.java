package com.ssafy.resolve.domain.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 아이디 설정 요청. 아이디 없이 가입한 회원(아이디 도입 전 가입)이 한 번만 정할 수 있다. 규칙은 가입과 같다. */
public record LoginIdRequest(
        @NotBlank(message = "아이디를 입력해 주세요.")
        @Pattern(regexp = Member.LOGIN_ID_REGEX, message = Member.LOGIN_ID_MESSAGE)
        String loginId
) {
}
