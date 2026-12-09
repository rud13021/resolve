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
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 회원가입 이메일 인증: 인증번호 받기 · 확인, 인증하지 않은 이메일은 가입 불가. DB 없이 모킹한다. */
class AuthServiceEmailCodeTest {

    private static final String EMAIL = "new@resolve.com";

    private MemberMapper memberMapper;
    private EmailVerificationService emailVerificationService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        emailVerificationService = mock(EmailVerificationService.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        authService = new AuthService(memberMapper, passwordEncoder, mock(JwtTokenProvider.class),
                emailVerificationService);
    }

    private SignupRequest signupRequest() {
        return new SignupRequest(EMAIL, "newuser", "Passw0rd!", "홍길동", "새닉네임", "고등학교", null, null, null, true);
    }

    @Test
    void 가입하지_않은_이메일이면_인증번호를_보낸다() {
        when(emailVerificationService.issue(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(new CodeIssueResult(300, 60));

        EmailCodeResponse response = authService.sendSignupCode(new EmailCodeRequest(" " + EMAIL + " "));

        verify(emailVerificationService).issue(EMAIL, VerificationPurpose.SIGNUP);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.expiresIn()).isEqualTo(300);
    }

    @Test
    void 이미_가입한_이메일이면_인증번호를_보내지_않고_409() {
        when(memberMapper.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> authService.sendSignupCode(new EmailCodeRequest(EMAIL)))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 인증번호_확인은_회원가입_용도로_검사한다() {
        authService.verifySignupCode(new EmailCodeVerifyRequest(EMAIL, "123456"));

        verify(emailVerificationService).verify(EMAIL, VerificationPurpose.SIGNUP, "123456");
    }

    @Test
    void 이메일_인증을_마치지_않으면_가입할_수_없다() {
        when(emailVerificationService.isRecentlyVerified(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(false);

        assertThatThrownBy(() -> authService.signup(signupRequest()))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_NOT_VERIFIED);
        assertThat(ErrorCode.EMAIL_NOT_VERIFIED.getField()).isEqualTo("code");
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void 인증을_마치면_가입되고_쓴_인증은_지운다() {
        when(emailVerificationService.isRecentlyVerified(EMAIL, VerificationPurpose.SIGNUP)).thenReturn(true);
        when(memberMapper.findById(any())).thenReturn(Member.builder()
                .memberId(1L).email(EMAIL).loginId("newuser").provider(Member.PROVIDER_LOCAL)
                .role(Member.ROLE_USER).status(Member.STATUS_ACTIVE).build());

        authService.signup(signupRequest());

        verify(memberMapper).insert(any());
        verify(emailVerificationService).consume(EMAIL, VerificationPurpose.SIGNUP);
    }

    @Test
    void 이메일이_중복이면_인증_여부보다_중복을_먼저_알려_준다() {
        when(memberMapper.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(signupRequest()))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
    }

    // ---- 요청 형식 (프론트 validateEmailCode 와 같은 규칙) ----

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "1234567", "12a456", " 123456", "１２３４５６"})
    void 인증번호는_6자리_숫자여야_한다(String code) {
        assertThat(validator.validate(new EmailCodeVerifyRequest(EMAIL, code))).isNotEmpty();
    }

    @Test
    void 인증번호_6자리_숫자는_통과한다() {
        assertThat(validator.validate(new EmailCodeVerifyRequest(EMAIL, "012345"))).isEmpty();
    }
}
