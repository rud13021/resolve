package com.ssafy.resolve.global.security;

/**
 * JWT 에서 꺼낸 로그인 회원 정보. SecurityContext 의 principal 로 저장된다.
 */
public record LoginMemberPrincipal(Long memberId, String role) {
}
