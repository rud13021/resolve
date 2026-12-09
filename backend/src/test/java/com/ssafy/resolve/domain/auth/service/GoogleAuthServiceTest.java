package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.GoogleLoginResponse;
import com.ssafy.resolve.domain.auth.dto.GoogleRestoreRequest;
import com.ssafy.resolve.domain.auth.dto.GoogleSignupRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.google.GoogleProfile;
import com.ssafy.resolve.domain.auth.google.GoogleTokenVerifier;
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
import org.mockito.ArgumentCaptor;

/** Google 로그인 · 가입. Google 토큰 검증과 DB 는 모킹한다. */
class GoogleAuthServiceTest {

    private static final String ID_TOKEN = "google-id-token";
    private static final GoogleProfile PROFILE = new GoogleProfile("sub-1", "user@gmail.com", true, "홍길동");

    private MemberMapper memberMapper;
    private GoogleTokenVerifier verifier;
    private EmailVerificationService emailVerificationService;
    private GoogleAuthService service;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        verifier = mock(GoogleTokenVerifier.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.createAccessToken(any(), any())).thenReturn("access-token");
        when(jwtTokenProvider.getAccessTokenExpirationMs()).thenReturn(3_600_000L);
        when(verifier.verify(ID_TOKEN)).thenReturn(PROFILE);
        emailVerificationService = mock(EmailVerificationService.class);
        service = new GoogleAuthService(memberMapper, jwtTokenProvider, verifier, emailVerificationService);
    }

    private static Member googleMember(String status) {
        return Member.builder().memberId(10L).email("user@gmail.com").provider(Member.PROVIDER_GOOGLE)
                .providerId("sub-1").nickname("길동").role(Member.ROLE_USER).status(status).build();
    }

    private static GoogleSignupRequest signupRequest(String nickname) {
        return new GoogleSignupRequest(ID_TOKEN, "홍길동", nickname, "고등학교", "1학년", null, null, true);
    }

    private void assertFails(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    /* ───── 로그인 ───── */

    @Test
    void 가입한_Google_계정이면_로그인된다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_ACTIVE));

        GoogleLoginResponse response = service.login(ID_TOKEN);

        assertThat(response.registered()).isTrue();
        assertThat(response.login().accessToken()).isEqualTo("access-token");
        assertThat(response.login().member().provider()).isEqualTo(Member.PROVIDER_GOOGLE);
        assertThat(response.profile()).isNull();
    }

    @Test
    void 처음_온_Google_계정이면_가입에_쓸_프로필을_돌려준다() {
        GoogleLoginResponse response = service.login(ID_TOKEN);

        assertThat(response.registered()).isFalse();
        assertThat(response.login()).isNull();
        assertThat(response.profile()).isEqualTo(new GoogleLoginResponse.Profile("user@gmail.com", "홍길동"));
    }

    @Test
    void Google_이름이_50자를_넘으면_잘라서_돌려준다() {
        when(verifier.verify(ID_TOKEN))
                .thenReturn(new GoogleProfile("sub-1", "user@gmail.com", true, "가".repeat(80)));

        assertThat(service.login(ID_TOKEN).profile().name()).hasSize(50);
    }

    @Test
    void 탈퇴한_Google_계정은_로그인되지_않고_탈퇴_계정임을_알려_준다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_INACTIVE));

        GoogleLoginResponse response = service.login(ID_TOKEN);

        assertThat(response.withdrawn()).isTrue();
        assertThat(response.registered()).isFalse();
        assertThat(response.login()).isNull();
        assertThat(response.profile().email()).isEqualTo("user@gmail.com");
        // 물어보기 전에는 상태를 바꾸지 않는다.
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    /* ───── 탈퇴 계정 복구 ───── */

    private static final String CODE = "123456";

    @Test
    void 복구_인증번호는_가입한_이메일로_보내고_주소는_가려서_알려_준다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_INACTIVE));
        when(emailVerificationService.issue("user@gmail.com", VerificationPurpose.RESTORE))
                .thenReturn(new CodeIssueResult(300, 60));

        EmailCodeResponse response = service.sendRestoreCode(ID_TOKEN);

        verify(emailVerificationService).issue("user@gmail.com", VerificationPurpose.RESTORE);
        assertThat(response.email()).isEqualTo("us***@gmail.com");
        assertThat(response.resendIn()).isEqualTo(60);
    }

    @Test
    void 탈퇴하지_않은_Google_계정은_복구_인증번호를_보내지_않는다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_ACTIVE));

        assertFails(() -> service.sendRestoreCode(ID_TOKEN), ErrorCode.ACCOUNT_ALREADY_ACTIVE);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 가입한_적_없는_Google_계정은_복구_인증번호를_받을_수_없다() {
        assertFails(() -> service.sendRestoreCode(ID_TOKEN), ErrorCode.MEMBER_NOT_FOUND);
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 인증번호가_맞으면_ACTIVE_로_바꾸고_로그인된다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_INACTIVE));
        when(memberMapper.findById(10L)).thenReturn(googleMember(Member.STATUS_ACTIVE));

        LoginResponse response = service.restore(new GoogleRestoreRequest(ID_TOKEN, CODE));

        verify(emailVerificationService).verify("user@gmail.com", VerificationPurpose.RESTORE, CODE);
        verify(memberMapper).updateStatus(10L, Member.STATUS_ACTIVE);
        verify(emailVerificationService).consume("user@gmail.com", VerificationPurpose.RESTORE);
        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.member().memberId()).isEqualTo(10L);
    }

    @Test
    void 인증번호가_틀리면_복구하지_않는다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_INACTIVE));
        doThrow(new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH))
                .when(emailVerificationService).verify("user@gmail.com", VerificationPurpose.RESTORE, "000000");

        assertFails(() -> service.restore(new GoogleRestoreRequest(ID_TOKEN, "000000")), ErrorCode.EMAIL_CODE_MISMATCH);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 이미_활성인_계정에_복구를_요청하면_상태를_바꾸지_않고_로그인된다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_ACTIVE));

        assertThat(service.restore(new GoogleRestoreRequest(ID_TOKEN, CODE)).accessToken()).isEqualTo("access-token");
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 가입한_적_없는_Google_계정은_복구할_수_없다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1")).thenReturn(null);

        assertFails(() -> service.restore(new GoogleRestoreRequest(ID_TOKEN, CODE)), ErrorCode.MEMBER_NOT_FOUND);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 복구도_Google_토큰_검증에_실패하면_거절한다() {
        when(verifier.verify("bad-token")).thenThrow(new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN));

        assertFails(() -> service.restore(new GoogleRestoreRequest("bad-token", CODE)), ErrorCode.INVALID_GOOGLE_TOKEN);
        assertFails(() -> service.sendRestoreCode("bad-token"), ErrorCode.INVALID_GOOGLE_TOKEN);
        verify(memberMapper, never()).updateStatus(any(), any());
        verify(emailVerificationService, never()).issue(anyString(), any());
    }

    @Test
    void 같은_이메일의_비밀번호_계정에는_자동으로_연결하지_않는다() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(1L).email("user@gmail.com").password("hash").provider(Member.PROVIDER_LOCAL)
                .status(Member.STATUS_ACTIVE).build());

        assertFails(() -> service.login(ID_TOKEN), ErrorCode.EMAIL_REGISTERED_WITH_PASSWORD);
    }

    /* ───── 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정 ───── */

    private void withdrawnPasswordAccountExists() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(1L).email("user@gmail.com").password("hash").provider(Member.PROVIDER_LOCAL)
                .status(Member.STATUS_INACTIVE).build());
    }

    @Test
    void 같은_이메일의_탈퇴한_비밀번호_계정이_있으면_로그인은_탈퇴_계정_복구_안내로_실패한다() {
        withdrawnPasswordAccountExists();

        assertFails(() -> service.login(ID_TOKEN), ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT);
        verify(memberMapper, never()).updateStatus(any(), any());
    }

    @Test
    void 같은_이메일의_탈퇴한_비밀번호_계정이_있으면_가입도_탈퇴_계정_복구_안내로_실패한다() {
        withdrawnPasswordAccountExists();

        assertFails(() -> service.signup(signupRequest("길동")), ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT);
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void 탈퇴_계정_복구_안내는_409_이고_data_code_로_구분된다() {
        assertThat(ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT.getStatus()).isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
        assertThat(ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT.isCodeExposed()).isTrue();
        // 같은 409 인 다른 코드는 code 를 내려 주지 않는다. (응답 형식 그대로)
        assertThat(ErrorCode.EMAIL_REGISTERED_WITH_PASSWORD.isCodeExposed()).isFalse();
        assertThat(ErrorCode.DUPLICATE_EMAIL.isCodeExposed()).isFalse();
    }

    @Test
    void 구글로_가입했다가_탈퇴한_계정은_지금처럼_withdrawn_으로_답한다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_INACTIVE));
        // 같은 이메일 계정(자기 자신)이 있어도 고유 ID 로 먼저 찾으므로 복구 안내 오류가 나지 않는다.
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(googleMember(Member.STATUS_INACTIVE));

        GoogleLoginResponse response = service.login(ID_TOKEN);

        assertThat(response.withdrawn()).isTrue();
        assertThat(response.login()).isNull();
    }

    @Test
    void 같은_이메일의_탈퇴_계정이_비밀번호_없는_계정이면_지금처럼_INACTIVE_MEMBER() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(2L).email("user@gmail.com").password(null).provider(Member.PROVIDER_GOOGLE)
                .providerId("other-sub").status(Member.STATUS_INACTIVE).build());

        assertFails(() -> service.login(ID_TOKEN), ErrorCode.INACTIVE_MEMBER);
    }

    @Test
    void Google_이_이메일을_확인하지_않은_계정은_거절한다() {
        when(verifier.verify(ID_TOKEN)).thenReturn(new GoogleProfile("sub-1", "user@gmail.com", false, "홍길동"));

        assertFails(() -> service.login(ID_TOKEN), ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
        assertFails(() -> service.signup(signupRequest("길동")), ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void 토큰_검증에_실패하면_그대로_실패한다() {
        when(verifier.verify("bad")).thenThrow(new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN));

        assertFails(() -> service.login("bad"), ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    /* ───── 가입 ───── */

    @Test
    void 가입하면_비밀번호_없이_저장하고_바로_로그인된다() {
        doAnswer(invocation -> {
            invocation.<Member>getArgument(0).setMemberId(10L);
            return 1;
        }).when(memberMapper).insert(any());
        when(memberMapper.findById(10L)).thenReturn(googleMember(Member.STATUS_ACTIVE));

        LoginResponse response = service.signup(signupRequest("길동"));

        ArgumentCaptor<Member> saved = ArgumentCaptor.forClass(Member.class);
        verify(memberMapper).insert(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("user@gmail.com");
        assertThat(saved.getValue().getPassword()).isNull();
        assertThat(saved.getValue().getProvider()).isEqualTo(Member.PROVIDER_GOOGLE);
        assertThat(saved.getValue().getProviderId()).isEqualTo("sub-1");
        assertThat(saved.getValue().getDailyGoalCount()).isEqualTo(5);
        assertThat(saved.getValue().getStatus()).isEqualTo(Member.STATUS_ACTIVE);
        assertThat(response.accessToken()).isEqualTo("access-token");
    }

    @Test
    void 이미_가입한_Google_계정으로는_다시_가입할_수_없다() {
        when(memberMapper.findByProvider(Member.PROVIDER_GOOGLE, "sub-1"))
                .thenReturn(googleMember(Member.STATUS_ACTIVE));

        assertFails(() -> service.signup(signupRequest("길동")), ErrorCode.DUPLICATE_EMAIL);
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void 가입_시에도_같은_이메일의_기존_계정이_있으면_막는다() {
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(1L).email("user@gmail.com").password("hash").status(Member.STATUS_ACTIVE).build());

        assertFails(() -> service.signup(signupRequest("길동")), ErrorCode.EMAIL_REGISTERED_WITH_PASSWORD);
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void 예약어와_중복_닉네임은_가입할_수_없다() {
        when(memberMapper.existsByNickname("영효개발자", null)).thenReturn(true);

        assertFails(() -> service.signup(signupRequest("탈퇴한회원")), ErrorCode.RESERVED_NICKNAME);
        assertFails(() -> service.signup(signupRequest("영효개발자")), ErrorCode.DUPLICATE_NICKNAME);
        verify(memberMapper, never()).insert(any());
    }
}
