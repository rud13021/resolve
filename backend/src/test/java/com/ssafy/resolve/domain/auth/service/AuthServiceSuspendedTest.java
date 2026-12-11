package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.dto.GoogleRestoreRequest;
import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.RestoreRequest;
import com.ssafy.resolve.domain.auth.google.GoogleProfile;
import com.ssafy.resolve.domain.auth.google.GoogleTokenVerifier;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 관리자가 정지(SUSPENDED)한 계정: 로그인 · 계정 복구 모두 403 SUSPENDED_ACCOUNT 로 거절하고, 상태를 바꾸지 않는다.
 * (복구 흐름으로 스스로 정지를 풀 수 없어야 한다) 비밀번호가 틀리면 정지 여부를 알려 주지 않고 401 이다. DB 없이 모킹한다.
 */
class AuthServiceSuspendedTest {

    private static final String EMAIL = "user@resolve.com";
    private static final String PASSWORD = "Passw0rd!";
    private static final String ID_TOKEN = "google-id-token";
    private static final String REASON = "커뮤니티 운영 정책 위반";

    private MemberMapper memberMapper;
    private EmailVerificationService emailVerificationService;
    private AuthService authService;
    private GoogleAuthService googleAuthService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        emailVerificationService = mock(EmailVerificationService.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), any())).thenReturn("token");
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        authService = new AuthService(memberMapper, passwordEncoder, jwtTokenProvider, emailVerificationService);

        GoogleTokenVerifier verifier = mock(GoogleTokenVerifier.class);
        when(verifier.verify(ID_TOKEN)).thenReturn(new GoogleProfile("sub-1", "user@gmail.com", true, "홍길동"));
        googleAuthService = new GoogleAuthService(memberMapper, jwtTokenProvider, verifier, emailVerificationService);
    }

    private void suspendedLocalMember() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(Member.builder()
                .memberId(1L).email(EMAIL).password("hashed").provider(Member.PROVIDER_LOCAL)
                .role(Member.ROLE_USER).status(Member.STATUS_SUSPENDED).suspendedReason(REASON).build());
    }

    private void suspendedGoogleMember() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1")).thenReturn(Member.builder()
                .memberId(2L).email("user@gmail.com").provider(Member.PROVIDER_GOOGLE).providerId("sub-1")
                .role(Member.ROLE_USER).status(Member.STATUS_SUSPENDED).suspendedReason(REASON).build());
    }

    private static void assertSuspended(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.SUSPENDED_ACCOUNT);
    }

    @Test
    void 정지_오류는_403_이고_프론트가_구분하도록_코드를_내려_준다() {
        assertThat(ErrorCode.SUSPENDED_ACCOUNT.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ErrorCode.SUSPENDED_ACCOUNT.isCodeExposed()).isTrue();
        assertThat(ErrorCode.SUSPENDED_ACCOUNT.getMessage()).isEqualTo("이용이 정지된 계정입니다.");
    }

    @Test
    void 비밀번호가_맞으면_정지_사유를_함께_알려_준다() {
        suspendedLocalMember();

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("reason").isEqualTo(REASON);
        assertThatThrownBy(() -> authService.restore(new RestoreRequest(EMAIL, PASSWORD, "123456")))
                .extracting("reason").isEqualTo(REASON);
    }

    @Test
    void Google_이_본인을_확인하면_정지_사유를_함께_알려_준다() {
        suspendedGoogleMember();

        assertThatThrownBy(() -> googleAuthService.login(ID_TOKEN))
                .isInstanceOf(BusinessException.class)
                .extracting("reason").isEqualTo(REASON);
        assertThatThrownBy(() -> googleAuthService.restore(new GoogleRestoreRequest(ID_TOKEN, "123456")))
                .extracting("reason").isEqualTo(REASON);
    }

    @Test
    void 비밀번호가_틀리면_정지_사유를_알려_주지_않는다() {
        suspendedLocalMember();

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong-password")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode", "reason").containsExactly(ErrorCode.LOGIN_FAILED, null);
    }

    @Test
    void 정지된_계정은_비밀번호가_맞으면_로그인을_403_으로_거절한다() {
        suspendedLocalMember();

        assertSuspended(() -> authService.login(new LoginRequest(EMAIL, PASSWORD)));
    }

    @Test
    void 정지된_계정도_비밀번호가_틀리면_정지_여부를_알리지_않고_401_이다() {
        suspendedLocalMember();

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong-password")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        assertThat(ErrorCode.LOGIN_FAILED.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 정지된_계정은_복구_인증번호를_받을_수_없다() {
        suspendedLocalMember();

        assertSuspended(() -> authService.sendRestoreCode(new LoginRequest(EMAIL, PASSWORD)));
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 정지된_계정은_복구로_정지를_풀_수_없다() {
        suspendedLocalMember();

        assertSuspended(() -> authService.restore(new RestoreRequest(EMAIL, PASSWORD, "123456")));
        verify(emailVerificationService, never()).verify(anyString(), any(), anyString());
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 복구_인증_중에_정지되면_로그인시키지_않는다() {
        // 확인할 때는 탈퇴 상태였지만, 복구하는 사이 관리자가 정지해 updateStatus 가 바꾸지 못한 경우
        when(memberMapper.findByEmail(EMAIL)).thenReturn(Member.builder()
                .memberId(1L).email(EMAIL).password("hashed").status(Member.STATUS_INACTIVE).build());
        when(memberMapper.findById(1L)).thenReturn(Member.builder()
                .memberId(1L).email(EMAIL).password("hashed").status(Member.STATUS_SUSPENDED).build());

        assertSuspended(() -> authService.restore(new RestoreRequest(EMAIL, PASSWORD, "123456")));
    }

    @Test
    void 정지된_Google_계정은_로그인을_403_으로_거절한다() {
        suspendedGoogleMember();

        assertSuspended(() -> googleAuthService.login(ID_TOKEN));
    }

    @Test
    void 정지된_Google_계정은_복구_인증번호를_받거나_복구할_수_없다() {
        suspendedGoogleMember();

        assertSuspended(() -> googleAuthService.sendRestoreCode(ID_TOKEN));
        assertSuspended(() -> googleAuthService.restore(new GoogleRestoreRequest(ID_TOKEN, "123456")));
        verify(emailVerificationService, never()).issue(anyString(), any());
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 같은_이메일의_정지된_계정이_있으면_Google_가입은_이미_가입된_계정으로_안내한다() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(3L).email("user@gmail.com").password("hashed").status(Member.STATUS_SUSPENDED).build());

        assertThatThrownBy(() -> googleAuthService.login(ID_TOKEN))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_REGISTERED_WITH_PASSWORD);
    }
}
