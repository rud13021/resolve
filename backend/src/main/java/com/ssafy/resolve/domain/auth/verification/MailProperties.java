package com.ssafy.resolve.domain.auth.verification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 인증 메일 설정 (application.yml 의 app.mail.*).
 * SMTP 접속 정보는 Spring 표준 설정 spring.mail.* 에 둔다. spring.mail.host 가 비어 있으면 메일 발송은 꺼진 상태로 동작한다.
 *
 * @param from 보내는 사람 주소. 비어 있으면 spring.mail.username 을 쓴다.
 */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(String from) {
}
