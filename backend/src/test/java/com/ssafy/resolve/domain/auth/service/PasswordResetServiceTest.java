package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.dto.EmailCodeRequest;
import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeVerifyRequest;
import com.ssafy.resolve.domain.auth.dto.PasswordResetRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 비밀번호 찾기: 가입 이메일로 인증번호 받기 → 확인 → 같은 번호로 새 비밀번호 설정. DB 없이 모킹한다. */
class PasswordResetServiceTest {

    private static final String EMAIL = "user@resolve.com";
    private static final String CODE = "123456";
    private static final String NEW_PASSWORD = "NewPassw0rd!";

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private EmailVerificationService emailVerificationService;
    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailVerificationService = mock(EmailVerificationService.class);
        when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-hashed");
        passwordResetService = new PasswordResetService(memberMapper, passwordEncoder, emailVerificationService);
    }

    private Member member(String status) {
        return Member.builder()
                .memberId(1L).email(EMAIL).loginId("user01").password("hashed")
                .provider(Member.PROVIDER_LOCAL).role(Member.ROLE_USER).status(status).build();
    }

    private Member googleMember() {
        return Member.builder()
                .memberId(2L).email(EMAIL).password(null).provider(Member.PROVIDER_GOOGLE)
                .providerId("sub-1").role(Member.ROLE_USER).status(Member.STATUS_ACTIVE).build();
    }

    // ---- 인증번호 받기 ----

    @Test
    void 가입하지_않은_이메일이면_404_이고_인증번호를_보내지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> passwordResetService.sendCode(new EmailCodeRequest(EMAIL)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode", "field")
                .containsExactly(ErrorCode.PASSWORD_RESET_EMAIL_NOT_FOUND, "email");
        assertThat(ErrorCode.PASSWORD_RESET_EMAIL_NOT_FOUND.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void Google_가입_회원은_비밀번호가_없으므로_400_이고_인증번호를_보내지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(googleMember());

        assertThatThrownBy(() -> passwordResetService.sendCode(new EmailCodeRequest(EMAIL)))
                .extracting("errorCode", "field")
                .containsExactly(ErrorCode.PASSWORD_RESET_GOOGLE_ACCOUNT, "email");
        assertThat(ErrorCode.PASSWORD_RESET_GOOGLE_ACCOUNT.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 이메일_비밀번호_회원이면_비밀번호_재설정_용도로_보내고_유효_시간을_알려_준다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_ACTIVE));
        when(emailVerificationService.issue(EMAIL, VerificationPurpose.PASSWORD_RESET))
                .thenReturn(new CodeIssueResult(300, 60));

        EmailCodeResponse response = passwordResetService.sendCode(new EmailCodeRequest(" " + EMAIL + " "));

        verify(emailVerificationService).issue(EMAIL, VerificationPurpose.PASSWORD_RESET);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.expiresIn()).isEqualTo(300);
        assertThat(response.resendIn()).isEqualTo(60);
    }

    @Test
    void 탈퇴한_회원도_인증번호를_받을_수_있다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));
        when(emailVerificationService.issue(EMAIL, VerificationPurpose.PASSWORD_RESET))
                .thenReturn(new CodeIssueResult(300, 60));

        passwordResetService.sendCode(new EmailCodeRequest(EMAIL));

        verify(emailVerificationService).issue(EMAIL, VerificationPurpose.PASSWORD_RESET);
    }

    // ---- 인증번호 확인 ----

    @Test
    void 인증번호_확인은_비밀번호_재설정_용도로_확인한다() {
        passwordResetService.verifyCode(new EmailCodeVerifyRequest(" " + EMAIL, CODE));

        verify(emailVerificationService).verify(EMAIL, VerificationPurpose.PASSWORD_RESET, CODE);
    }

    @Test
    void 틀린_횟수가_남도록_인증번호_확인은_BusinessException_으로_롤백하지_않는다() throws Exception {
        var transactional = PasswordResetService.class
                .getMethod("verifyCode", EmailCodeVerifyRequest.class)
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(transactional.noRollbackFor()).contains(BusinessException.class);
    }

    // ---- 새 비밀번호 설정 ----

    @Test
    void 인증이_확인되지_않으면_EMAIL_NOT_VERIFIED_이고_비밀번호를_바꾸지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_ACTIVE));
        when(emailVerificationService.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, CODE,
                PasswordResetService.RESET_WINDOW)).thenReturn(false);

        assertThatThrownBy(() -> passwordResetService.resetPassword(
                new PasswordResetRequest(EMAIL, CODE, NEW_PASSWORD)))
                .extracting("errorCode", "field")
                .containsExactly(ErrorCode.EMAIL_NOT_VERIFIED, "code");
        verify(memberMapper, never()).updatePassword(any(), any());
        verify(emailVerificationService, never()).consume(anyString(), any());
    }

    @Test
    void 인증이_확인되면_인코딩한_비밀번호로_바꾸고_인증을_지운다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_ACTIVE));
        when(emailVerificationService.isVerifiedWithCode(EMAIL, VerificationPurpose.PASSWORD_RESET, CODE,
                PasswordResetService.RESET_WINDOW)).thenReturn(true);

        passwordResetService.resetPassword(new PasswordResetRequest(" " + EMAIL + " ", CODE, NEW_PASSWORD));

        verify(memberMapper).updatePassword(1L, "new-hashed");
        verify(emailVerificationService).consume(EMAIL, VerificationPurpose.PASSWORD_RESET);
    }

    @Test
    void 새_비밀번호를_설정할_때도_가입하지_않았거나_Google_가입이면_바꾸지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(null);
        assertThatThrownBy(() -> passwordResetService.resetPassword(
                new PasswordResetRequest(EMAIL, CODE, NEW_PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_RESET_EMAIL_NOT_FOUND);

        when(memberMapper.findByEmail(EMAIL)).thenReturn(googleMember());
        assertThatThrownBy(() -> passwordResetService.resetPassword(
                new PasswordResetRequest(EMAIL, CODE, NEW_PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_RESET_GOOGLE_ACCOUNT);

        verify(memberMapper, never()).updatePassword(any(), any());
        verify(emailVerificationService, never()).isVerifiedWithCode(anyString(), any(), anyString(), any());
    }
}
