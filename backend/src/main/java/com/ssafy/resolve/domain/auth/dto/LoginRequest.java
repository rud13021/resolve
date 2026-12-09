package com.ssafy.resolve.domain.auth.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

/**
 * 로그인 요청 (F1310). identifier 에는 이메일 또는 아이디를 넣는다. ('@' 가 있으면 이메일로 본다)
 * 예전 요청 형식인 "email" 필드도 identifier 로 받아들인다.
 */
public record LoginRequest(
        @JsonAlias("email")
        @NotBlank(message = "이메일 또는 아이디를 입력해 주세요.")
        String identifier,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        String password
) {
}
