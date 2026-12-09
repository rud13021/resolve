package com.ssafy.resolve.domain.auth.dto;

/**
 * Google 로그인 응답.
 * - 이미 가입한 Google 계정: registered = true, login 에 일반 로그인과 같은 값(accessToken · 회원 정보)
 * - 처음 온 Google 계정: registered = false, profile 에 Google 이 알려 준 이메일 · 이름
 *   → 프론트는 닉네임 · 학교급 · 약관 동의를 받아 POST /api/auth/google/signup 을 호출한다.
 * - 탈퇴한 Google 계정: registered = false, withdrawn = true, profile 에 이메일 · 이름 (로그인되지 않는다)
 *   → 프론트는 복구할지 물어본 뒤 POST /api/auth/google/restore 를 호출한다.
 */
public record GoogleLoginResponse(boolean registered, boolean withdrawn, LoginResponse login, Profile profile) {

    public record Profile(String email, String name) {
    }

    public static GoogleLoginResponse registered(LoginResponse login) {
        return new GoogleLoginResponse(true, false, login, null);
    }

    public static GoogleLoginResponse notRegistered(String email, String name) {
        return new GoogleLoginResponse(false, false, null, new Profile(email, name));
    }

    public static GoogleLoginResponse withdrawn(String email, String name) {
        return new GoogleLoginResponse(false, true, null, new Profile(email, name));
    }
}
