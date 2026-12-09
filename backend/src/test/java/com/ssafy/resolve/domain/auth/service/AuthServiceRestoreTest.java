package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.RestoreRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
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
 * 탈퇴한 이메일 · 비밀번호 계정: 로그인은 403 으로 알려 주고,
 * POST /api/auth/restore/send-code 로 가입한 이메일에 인증번호를 보낸 뒤 POST /api/auth/restore 로 복구한다. DB 없이 모킹한다.
 */
class AuthServiceRestoreTest {

    private static final String EMAIL = "user@resolve.com";
    private static final String PASSWORD = "Passw0rd!";
    private static final String CODE = "123456";

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private EmailVerificationService emailVerificationService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailVerificationService = mock(EmailVerificationService.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), any())).thenReturn("token");
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        authService = new AuthService(memberMapper, passwordEncoder, jwtTokenProvider, emailVerificationService);
    }

    private Member member(String status) {
        return Member.builder()
                .memberId(1L).email(EMAIL).loginId("user01").password("hashed")
                .provider(Member.PROVIDER_LOCAL).role(Member.ROLE_USER).status(status).build();
    }

    // ---- 로그인 ----

    @Test
    void 탈퇴한_계정은_비밀번호가_맞으면_403_으로_알려_주고_로그인시키지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, PASSWORD)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.WITHDRAWN_MEMBER);
        assertThat(ErrorCode.WITHDRAWN_MEMBER.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 탈퇴한_계정이라도_비밀번호가_틀리면_탈퇴_여부를_알려_주지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "wrong")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    // ---- 복구 인증번호 받기 ----

    @Test
    void 복구_인증번호는_가입한_이메일로_보내고_주소는_가려서_알려_준다() {
        when(memberMapper.findByLoginId("user01")).thenReturn(member(Member.STATUS_INACTIVE));
        when(emailVerificationService.issue(EMAIL, VerificationPurpose.RESTORE))
                .thenReturn(new CodeIssueResult(300, 60));

        EmailCodeResponse response = authService.sendRestoreCode(new LoginRequest("user01", PASSWORD));

        verify(emailVerificationService).issue(EMAIL, VerificationPurpose.RESTORE);
        assertThat(response.email()).isEqualTo("us***@resolve.com");
        assertThat(response.expiresIn()).isEqualTo(300);
        assertThat(response.resendIn()).isEqualTo(60);
    }

    @Test
    void 비밀번호가_틀리면_복구_인증번호를_보내지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));

        assertThatThrownBy(() -> authService.sendRestoreCode(new LoginRequest(EMAIL, "wrong")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 탈퇴하지_않은_계정은_복구_인증번호를_보내지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_ACTIVE));

        assertThatThrownBy(() -> authService.sendRestoreCode(new LoginRequest(EMAIL, PASSWORD)))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCOUNT_ALREADY_ACTIVE);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 이메일_가리기() {
        assertThat(AuthService.maskEmail("user@gmail.com")).isEqualTo("us***@gmail.com");
        assertThat(AuthService.maskEmail("a@gmail.com")).isEqualTo("a***@gmail.com");
    }

    // ---- 복구 ----

    @Test
    void 인증번호가_맞으면_ACTIVE_로_되돌리고_로그인시킨다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));
        when(memberMapper.findById(1L)).thenReturn(member(Member.STATUS_ACTIVE));

        LoginResponse response = authService.restore(new RestoreRequest(EMAIL, PASSWORD, CODE));

        verify(emailVerificationService).verify(EMAIL, VerificationPurpose.RESTORE, CODE);
        verify(memberMapper).updateStatus(1L, Member.STATUS_ACTIVE);
        verify(emailVerificationService).consume(EMAIL, VerificationPurpose.RESTORE);
        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(response.member().memberId()).isEqualTo(1L);
    }

    @Test
    void 아이디로도_복구할_수_있고_인증번호는_가입한_이메일_기준으로_확인한다() {
        when(memberMapper.findByLoginId("user01")).thenReturn(member(Member.STATUS_INACTIVE));
        when(memberMapper.findById(1L)).thenReturn(member(Member.STATUS_ACTIVE));

        authService.restore(new RestoreRequest("User01", PASSWORD, CODE));

        verify(emailVerificationService).verify(EMAIL, VerificationPurpose.RESTORE, CODE);
        verify(memberMapper).updateStatus(1L, Member.STATUS_ACTIVE);
    }

    @Test
    void 인증번호가_틀리면_복구하지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));
        doThrow(new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH))
                .when(emailVerificationService).verify(EMAIL, VerificationPurpose.RESTORE, "000000");

        assertThatThrownBy(() -> authService.restore(new RestoreRequest(EMAIL, PASSWORD, "000000")))
                .extracting("errorCode").isEqualTo(ErrorCode.EMAIL_CODE_MISMATCH);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 이미_활성인_계정은_상태를_바꾸지_않고_그대로_로그인시킨다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_ACTIVE));

        LoginResponse response = authService.restore(new RestoreRequest(EMAIL, PASSWORD, CODE));

        verify(memberMapper, never()).updateStatus(any(), any());
        assertThat(response.accessToken()).isEqualTo("token");
    }

    @Test
    void 비밀번호가_틀리면_인증번호를_보지도_않고_복구하지_않는다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(member(Member.STATUS_INACTIVE));

        assertThatThrownBy(() -> authService.restore(new RestoreRequest(EMAIL, "wrong", CODE)))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        verify(emailVerificationService, never()).verify(anyString(), any(), anyString());
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 없는_계정은_복구할_수_없다() {
        when(memberMapper.findByEmail(EMAIL)).thenReturn(null);

        assertThatThrownBy(() -> authService.restore(new RestoreRequest(EMAIL, PASSWORD, CODE)))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 비밀번호가_없는_Google_가입_계정은_이_경로로_복구할_수_없다() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(2L).email("user@gmail.com").password(null).provider(Member.PROVIDER_GOOGLE)
                .providerId("sub-1").status(Member.STATUS_INACTIVE).build());

        assertThatThrownBy(() -> authService.restore(new RestoreRequest("user@gmail.com", PASSWORD, CODE)))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        verify(memberMapper, never()).updateStatus(any(), any());
    }
}
