package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 이메일 · 닉네임 중복 확인 (GET /api/auth/check-email, /check-nickname). MemberMapper 는 모킹한다. */
class AuthServiceAvailabilityTest {

    private MemberMapper memberMapper;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        authService = new AuthService(memberMapper, mock(PasswordEncoder.class), mock(JwtTokenProvider.class),
                mock(EmailVerificationService.class));
    }

    @Test
    void 가입되지_않은_이메일은_사용할_수_있다() {
        when(memberMapper.existsByEmail("new@resolve.com")).thenReturn(false);

        assertThat(authService.checkEmail("new@resolve.com").available()).isTrue();
    }

    @Test
    void 이미_가입된_이메일은_사용할_수_없다() {
        when(memberMapper.existsByEmail("test1@resolve.com")).thenReturn(true);

        assertThat(authService.checkEmail("  test1@resolve.com ").available()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "no-at-sign", "a@b", "a b@c.com", "@c.com"})
    void 이메일_형식이_틀리면_400_이고_DB_를_조회하지_않는다(String email) {
        assertThatThrownBy(() -> authService.checkEmail(email))
                .isInstanceOf(BusinessException.class)
                .hasMessage("이메일 형식이 올바르지 않습니다.")
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(memberMapper, never()).existsByEmail(anyString());
    }

    @Test
    void 이메일이_100자를_넘으면_400() {
        String email = "a".repeat(95) + "@b.com";

        assertThatThrownBy(() -> authService.checkEmail(email))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 쓰이지_않은_닉네임은_사용할_수_있다() {
        when(memberMapper.existsByNickname("새닉네임", null)).thenReturn(false);

        assertThat(authService.checkNickname("새닉네임", null).available()).isTrue();
    }

    @Test
    void 이미_쓰이는_닉네임은_사용할_수_없다() {
        when(memberMapper.existsByNickname("영효개발자", null)).thenReturn(true);

        assertThat(authService.checkNickname("영효개발자", null).available()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"탈퇴한 회원", "탈퇴한회원", "탈퇴한  회원", "탈퇴한​ 회원"})
    void 예약어와_그_변형은_사용할_수_없고_DB_를_조회하지_않는다(String nickname) {
        assertThat(authService.checkNickname(nickname, null).available()).isFalse();
        verify(memberMapper, never()).existsByNickname(anyString(), any());
    }

    @Test
    void 로그인_상태면_본인_닉네임은_제외하고_검사한다() {
        when(memberMapper.existsByNickname("내닉네임", 7L)).thenReturn(false);

        assertThat(authService.checkNickname("내닉네임", 7L).available()).isTrue();
        verify(memberMapper).existsByNickname("내닉네임", 7L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "가", "123456789012345678901"})
    void 닉네임_길이가_2_20자를_벗어나면_400(String nickname) {
        assertThatThrownBy(() -> authService.checkNickname(nickname, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("닉네임은 2~20자로 입력해 주세요.")
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(memberMapper, never()).existsByNickname(anyString(), any());
    }
}
