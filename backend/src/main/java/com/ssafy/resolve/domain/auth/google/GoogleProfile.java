package com.ssafy.resolve.domain.auth.google;

/**
 * 검증된 Google ID 토큰에서 꺼낸 계정 정보.
 *
 * @param subject       Google 계정 고유 ID (ID 토큰의 sub). 이메일이 바뀌어도 변하지 않으므로 회원 식별에 쓴다.
 * @param emailVerified Google 이 이메일 소유를 확인했는지
 */
public record GoogleProfile(String subject, String email, boolean emailVerified, String name) {
}
