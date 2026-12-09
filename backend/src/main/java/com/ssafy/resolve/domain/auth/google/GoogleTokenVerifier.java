package com.ssafy.resolve.domain.auth.google;

/**
 * 프론트(Google Identity Services)가 받은 ID 토큰을 검증한다.
 */
public interface GoogleTokenVerifier {

    /**
     * @throws com.ssafy.resolve.global.exception.BusinessException
     *         GOOGLE_LOGIN_NOT_CONFIGURED(클라이언트 ID 미설정) · INVALID_GOOGLE_TOKEN(서명 · 대상 · 만료 불일치)
     *         · GOOGLE_LOGIN_UNAVAILABLE(Google 공개키를 받아오지 못함)
     */
    GoogleProfile verify(String idToken);
}
