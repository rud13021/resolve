package com.ssafy.resolve.domain.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Google 로그인 요청. idToken 은 프론트의 Google 버튼(Google Identity Services)이 돌려준 credential 값이다.
 */
public record GoogleLoginRequest(
        @NotBlank(message = "Google 인증 정보가 없습니다. 다시 시도해 주세요.")
        String idToken
) {
}
