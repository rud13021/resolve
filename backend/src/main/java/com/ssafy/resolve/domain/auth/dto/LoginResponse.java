package com.ssafy.resolve.domain.auth.dto;

import com.ssafy.resolve.domain.member.dto.MemberResponse;

/**
 * 로그인 응답 (F1310). 프론트는 accessToken 을 저장해 Authorization: Bearer <accessToken> 으로 보낸다.
 * expiresIn 단위: 초
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        MemberResponse member
) {
    public static LoginResponse of(String accessToken, long expirationMs, MemberResponse member) {
        return new LoginResponse(accessToken, "Bearer", expirationMs / 1000, member);
    }
}
