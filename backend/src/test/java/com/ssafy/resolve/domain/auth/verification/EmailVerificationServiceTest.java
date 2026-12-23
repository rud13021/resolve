package com.ssafy.resolve.domain.auth.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** 인증번호 발급 · 확인 규칙 (유효 5분, 재발송 1분, 5회 제한, 해시 저장). 시각을 고정하고 DB · 메일은 모킹한다. */
class EmailVerificationServiceTest {

    private static final String EMAIL = "user@resolve.com";
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 12, 0, 0);
    /** 비밀번호 재설정에서 인증 뒤 허용하는 시간 */
    private static final Duration WITHIN = Duration.ofMinutes(10);

    private EmailVerificationMapper mapper;
    private VerificationMailSender mailSender;
    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        mapper = mock(EmailVerificationMapper.class);
        mailSender = mock(VerificationMailSender.class);
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        service = new EmailVerificationService(mapper, mailSender, clock);
    }

    private EmailVerification saved(String code, LocalDateTime createdAt) {
        return EmailVerification.builder()
                .verificationId(7L).email(EMAIL).purpose(VerificationPurpose.SIGNUP)
                .codeHash(EmailVerificationService.hash(code)).attemptCount(0)
                .expiresAt(createdAt.plus(EmailVerificationService.CODE_TTL)).createdAt(createdAt).build();
    }

    // ---- 발급 ----

    @Test
    void 발급하면_6자리_번호를_메일로_보내고_해시만_저장한다() {
        CodeIssueResult result = service.issue(EMAIL, VerificationPurpose.SIGNUP);

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(mailSender).sendCode(eq(EMAIL), eq(VerificationPurpose.SIGNUP), code.capture(), eq(5L));
        assertThat(code.getValue()).matches("^\\d{6}$");

        ArgumentCaptor<EmailVerification> row = ArgumentCaptor.forClass(EmailVerification.class);
        verify(mapper).insert(row.capture());
        assertThat(row.getValue().getCodeHash())
                .isEqualTo(EmailVerificationService.hash(code.getValue()))
                .isNotEqualTo(code.getValue())
                .hasSize(64);
        assertThat(row.getValue().getExpiresAt()).isEqualTo(NOW.plusMinutes(5));
        assertThat(row.getValue().getCreatedAt()).isEqualTo(NOW);
        verify(mapper).deleteByEmailAndPurpose(EMAIL, VerificationPurpose.SIGNUP);
        assertThat(result.expiresIn()).isEqualTo(300);
        assertThat(result.resendIn()).isEqualTo(60);
    }

    @Test
    void 일분_안에_다시_받으면_429_이고_남은_초를_알려_준다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusSeconds(20)));

        assertThatThrownBy(() -> service.issue(EMAIL, VerificationPurpose.SIGNUP))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("40초")
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_TOO_SOON);
        verify(mailSender, never()).sendCode(anyString(), any(), anyString(), anyLong());
        verify(mapper, never()).insert(any());
    }

    @Test
    void 일분이_지나면_다시_받을_수_있다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusSeconds(60)));

        service.issue(EMAIL, VerificationPurpose.SIGNUP);

        verify(mailSender).sendCode(eq(EMAIL), eq(VerificationPurpose.SIGNUP), anyString(), eq(5L));
    }

    // ---- 확인 ----

    @Test
    void 맞는_번호면_인증_완료로_표시한다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusMinutes(1)));

        service.verify(EMAIL, VerificationPurpose.SIGNUP, "123456");

        verify(mapper).markVerified(7L, NOW);
    }

    @Test
    void 틀린_번호면_틀린_횟수를_올리고_남은_횟수를_알려_준다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusMinutes(1)));

        assertThatThrownBy(() -> service.verify(EMAIL, VerificationPurpose.SIGNUP, "000000"))
                .hasMessageContaining("남은 횟수 4회")
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_MISMATCH);
        verify(mapper).increaseAttemptCount(7L);
        verify(mapper, never()).markVerified(any(), any());
    }

    @Test
    void 다섯_번째로_틀리면_다시_받으라고_알려_준다() {
        EmailVerification row = saved("123456", NOW.minusMinutes(1));
        row.setAttemptCount(4);
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(row);

        assertThatThrownBy(() -> service.verify(EMAIL, VerificationPurpose.SIGNUP, "000000"))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_ATTEMPTS_EXCEEDED);
        verify(mapper).increaseAttemptCount(7L);
    }

    @Test
    void 다섯_번_틀린_뒤에는_맞는_번호도_받지_않는다() {
        EmailVerification row = saved("123456", NOW.minusMinutes(1));
        row.setAttemptCount(5);
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(row);

        assertThatThrownBy(() -> service.verify(EMAIL, VerificationPurpose.SIGNUP, "123456"))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_ATTEMPTS_EXCEEDED);
        verify(mapper, never()).markVerified(any(), any());
    }

    @Test
    void 오분이_지나면_만료된다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusMinutes(5)));

        assertThatThrownBy(() -> service.verify(EMAIL, VerificationPurpose.SIGNUP, "123456"))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_EXPIRED);
        verify(mapper, never()).markVerified(any(), any());
    }

    @Test
    void 받은_적이_없으면_먼저_받으라고_알려_준다() {
        assertThatThrownBy(() -> service.verify(EMAIL, VerificationPurpose.SIGNUP, "123456"))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_NOT_REQUESTED);
    }

    @Test
    void 이미_인증한_번호면_그대로_통과한다() {
        EmailVerification row = saved("123456", NOW.minusMinutes(10));
        row.setVerifiedAt(NOW.minusMinutes(8));
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(row);

        service.verify(EMAIL, VerificationPurpose.SIGNUP, "123456");

        verify(mapper, never()).markVerified(any(), any());
        verify(mapper, never()).increaseAttemptCount(any());
    }

    @Test
    void 틀린_횟수가_남도록_BusinessException_으로는_롤백하지_않는다() throws Exception {
        var transactional = EmailVerificationService.class
                .getMethod("verify", String.class, VerificationPurpose.class, String.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(transactional.noRollbackFor()).contains(BusinessException.class);
    }

    // ---- 인증 완료 여부 ----

    @Test
    void 인증하고_30분_안이면_인증된_이메일이다() {
        EmailVerification row = saved("123456", NOW.minusMinutes(20));
        row.setVerifiedAt(NOW.minusMinutes(29));
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(row);

        assertThat(service.isRecentlyVerified(EMAIL, VerificationPurpose.SIGNUP)).isTrue();
    }

    @Test
    void 인증하고_30분이_지났거나_인증하지_않았으면_인증되지_않은_이메일이다() {
        EmailVerification old = saved("123456", NOW.minusMinutes(40));
        old.setVerifiedAt(NOW.minusMinutes(30));
        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(old);
        assertThat(service.isRecentlyVerified(EMAIL, VerificationPurpose.SIGNUP)).isFalse();

        when(mapper.findLatest(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(saved("123456", NOW.minusMinutes(1)));
        assertThat(service.isRecentlyVerified(EMAIL, VerificationPurpose.SIGNUP)).isFalse();

        when(mapper.findLatest(EMAIL, VerificationPurpose.RESTORE)).thenReturn(null);
        assertThat(service.isRecentlyVerified(EMAIL, VerificationPurpose.RESTORE)).isFalse();
    }

    // ---- 번호까지 다시 대조 (비밀번호 재설정) ----

    private EmailVerification verifiedAt(LocalDateTime verifiedAt) {
        EmailVerification row = saved("123456", verifiedAt.minusMinutes(1));
        row.setPurpose(VerificationPurpose.PASSWORD_RESET);
        row.setVerifiedAt(verifiedAt);
        return row;
    }

    @Test
    void 인증했고_번호가_같고_시간_안이면_인증된_번호다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.PASSWORD_RESET)).thenReturn(verifiedAt(NOW.minusMinutes(9)));

        assertThat(service.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, "123456", WITHIN)).isTrue();
        verify(mapper, never()).increaseAttemptCount(any());
    }

    @Test
    void 인증했어도_번호가_다르면_인증된_번호가_아니고_틀린_횟수도_올리지_않는다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.PASSWORD_RESET)).thenReturn(verifiedAt(NOW.minusMinutes(1)));

        assertThat(service.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, "654321", WITHIN)).isFalse();
        verify(mapper, never()).increaseAttemptCount(any());
    }

    @Test
    void 인증한_지_정한_시간이_지나면_인증된_번호가_아니다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.PASSWORD_RESET)).thenReturn(verifiedAt(NOW.minusMinutes(10)));

        assertThat(service.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, "123456", WITHIN)).isFalse();
    }

    @Test
    void 아직_인증하지_않은_번호는_맞아도_인증된_번호가_아니다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.PASSWORD_RESET)).thenReturn(saved("123456", NOW.minusMinutes(1)));

        assertThat(service.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, "123456", WITHIN)).isFalse();
    }

    @Test
    void 받은_기록이_없으면_인증된_번호가_아니다() {
        when(mapper.findLatest(EMAIL, VerificationPurpose.PASSWORD_RESET)).thenReturn(null);

        assertThat(service.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, "123456", WITHIN)).isFalse();
    }
}
