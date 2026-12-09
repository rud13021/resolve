package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 아이디: 중복 확인(GET /api/auth/check-login-id), 가입 시 저장 · 중복, 이메일 또는 아이디 로그인. DB 없이 모킹한다. */
class AuthServiceLoginIdTest {

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private EmailVerificationService emailVerificationService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), any())).thenReturn("token");
        emailVerificationService = mock(EmailVerificationService.class);
        // 가입 테스트는 이메일 인증을 마친 상태로 본다. (인증 자체는 AuthServiceEmailCodeTest 에서 검사)
        when(emailVerificationService.isRecentlyVerified(anyString(), any())).thenReturn(true);
        authService = new AuthService(memberMapper, passwordEncoder, jwtTokenProvider, emailVerificationService);
    }

    private Member localMember() {
        return Member.builder()
                .memberId(1L).email("user@resolve.com").loginId("user01").password("hashed")
                .provider(Member.PROVIDER_LOCAL).role(Member.ROLE_USER).status(Member.STATUS_ACTIVE).build();
    }

    private SignupRequest signupRequest() {
        return new SignupRequest(
                "user@resolve.com", "user01", "Passw0rd!", "홍길동", "닉네임", "고등학교", null, null, null, true);
    }

    // ---- 중복 확인 ----

    @Test
    void 쓰이지_않은_아이디는_사용할_수_있다() {
        when(memberMapper.existsByLoginId("user01")).thenReturn(false);

        assertThat(authService.checkLoginId(" user01 ").available()).isTrue();
    }

    @Test
    void 이미_쓰이는_아이디는_사용할_수_없다() {
        when(memberMapper.existsByLoginId("user01")).thenReturn(true);

        assertThat(authService.checkLoginId("user01").available()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "1user", "User01", "user-01", "user@resolve.com", "abcdefghij01234567890"})
    void 규칙에_맞지_않는_아이디는_400_이고_DB_를_조회하지_않는다(String loginId) {
        assertThatThrownBy(() -> authService.checkLoginId(loginId))
                .isInstanceOf(BusinessException.class)
                .hasMessage(Member.LOGIN_ID_MESSAGE)
                .satisfies(e -> {
                    BusinessException exception = (BusinessException) e;
                    assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(exception.getField()).isEqualTo("loginId");
                });
        verify(memberMapper, never()).existsByLoginId(anyString());
    }

    @Test
    void 아이디가_null_이어도_400() {
        assertThatThrownBy(() -> authService.checkLoginId(null))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    // ---- 가입 ----

    @Test
    void 가입하면_아이디가_함께_저장된다() {
        when(passwordEncoder.encode("Passw0rd!")).thenReturn("hashed");
        when(memberMapper.findById(any())).thenReturn(localMember());

        assertThat(authService.signup(signupRequest()).loginId()).isEqualTo("user01");

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberMapper).insert(saved.capture());
        assertThat(saved.getValue().getLoginId()).isEqualTo("user01");
        assertThat(saved.getValue().getProvider()).isEqualTo(Member.PROVIDER_LOCAL);
    }

    @Test
    void 이미_쓰이는_아이디로_가입하면_409_이고_필드는_loginId_다() {
        when(memberMapper.existsByLoginId("user01")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(signupRequest()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_LOGIN_ID);
        assertThat(ErrorCode.DUPLICATE_LOGIN_ID.getField()).isEqualTo("loginId");
        verify(memberMapper, never()).insert(any());
    }

    // ---- 로그인 ----

    @Test
    void 아이디로_로그인할_수_있다() {
        when(memberMapper.findByLoginId("user01")).thenReturn(localMember());
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);

        LoginResponse response = authService.login(new LoginRequest("user01", "Passw0rd!"));

        assertThat(response.accessToken()).isEqualTo("token");
        verify(memberMapper, never()).findByEmail(anyString());
    }

    @Test
    void 이메일로도_로그인할_수_있다() {
        when(memberMapper.findByEmail("user@resolve.com")).thenReturn(localMember());
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);

        LoginResponse response = authService.login(new LoginRequest(" user@resolve.com ", "Passw0rd!"));

        assertThat(response.accessToken()).isEqualTo("token");
        verify(memberMapper, never()).findByLoginId(anyString());
    }

    @Test
    void 아이디는_대문자로_입력해도_소문자로_찾는다() {
        when(memberMapper.findByLoginId("user01")).thenReturn(localMember());
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);

        assertThat(authService.login(new LoginRequest("  USER01 ", "Passw0rd!")).accessToken()).isEqualTo("token");
    }

    @Test
    void 없는_아이디는_이메일_로그인과_같은_오류로_실패한다() {
        when(memberMapper.findByLoginId("nobody")).thenReturn(null);

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody", "Passw0rd!")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    void 아이디가_맞아도_비밀번호가_틀리면_실패한다() {
        when(memberMapper.findByLoginId("user01")).thenReturn(localMember());
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user01", "wrong")))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
    }

    @Test
    void 탈퇴한_회원은_아이디로도_로그인할_수_없다() {
        Member member = localMember();
        member.setStatus(Member.STATUS_INACTIVE);
        when(memberMapper.findByLoginId("user01")).thenReturn(member);
        when(passwordEncoder.matches("Passw0rd!", "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("user01", "Passw0rd!")))
                .extracting("errorCode").isEqualTo(ErrorCode.WITHDRAWN_MEMBER);
    }

    // ---- 요청 형식 ----

    @Test
    void 로그인_요청은_identifier_와_예전_email_필드를_모두_받는다() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();

        LoginRequest current = objectMapper.readValue(
                "{\"identifier\":\"user01\",\"password\":\"pw\"}", LoginRequest.class);
        LoginRequest legacy = objectMapper.readValue(
                "{\"email\":\"user@resolve.com\",\"password\":\"pw\"}", LoginRequest.class);

        assertThat(current.identifier()).isEqualTo("user01");
        assertThat(legacy.identifier()).isEqualTo("user@resolve.com");
    }
}
