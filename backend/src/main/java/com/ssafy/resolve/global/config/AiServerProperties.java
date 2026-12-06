package com.ssafy.resolve.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FastAPI AI 서버 접속 정보 (application.yml 의 app.ai-server.*).
 * 프론트는 AI 서버를 직접 호출하지 않고, Spring Boot 가 이 주소로 호출한다.
 */
@ConfigurationProperties(prefix = "app.ai-server")
public record AiServerProperties(String baseUrl) {
}
