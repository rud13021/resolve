package com.ssafy.resolve.global.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 설정 (application-secret.yml 의 jwt.*).
 * secret 은 HS256 서명용으로 32바이트 이상이어야 한다.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret, long accessTokenExpirationMs) {
}
