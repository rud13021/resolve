package com.ssafy.resolve.domain.auth.google;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Google 로그인 설정 (application.yml 의 app.google.*).
 * clientId 가 비어 있으면 Google 로그인은 꺼진 상태로 동작한다.
 */
@ConfigurationProperties(prefix = "app.google")
public record GoogleProperties(String clientId) {
}
