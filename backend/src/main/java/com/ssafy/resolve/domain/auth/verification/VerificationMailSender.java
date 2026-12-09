package com.ssafy.resolve.domain.auth.verification;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 인증번호 메일을 보낸다.
 * JavaMailSender 는 spring.mail.host 를 설정했을 때만 만들어지므로, 설정 전에는 MAIL_NOT_CONFIGURED(503) 로 답한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerificationMailSender {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final MailProperties mailProperties;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    public void sendCode(String to, VerificationPurpose purpose, String code, long validMinutes) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new BusinessException(ErrorCode.MAIL_NOT_CONFIGURED);
        }

        SimpleMailMessage message = new SimpleMailMessage();
        String from = StringUtils.hasText(mailProperties.from()) ? mailProperties.from() : mailUsername;
        if (StringUtils.hasText(from)) {
            message.setFrom(from);
        }
        message.setTo(to);
        message.setSubject("[Re:Solve] " + purpose.label() + " 인증번호");
        message.setText("""
                안녕하세요, Re:Solve 입니다.

                %s 인증번호는 [%s] 입니다.
                %d분 안에 화면에 입력해 주세요.

                본인이 요청하지 않았다면 이 메일은 무시하셔도 됩니다.
                """.formatted(purpose.label(), code, validMinutes));

        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.warn("인증 메일 발송 실패: purpose={}, reason={}", purpose, e.getMessage());
            throw new BusinessException(ErrorCode.MAIL_SEND_FAILED);
        }
    }
}
