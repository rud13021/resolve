package com.ssafy.resolve.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 비밀번호 로그인과 Google 가입 회원의 관계 */
class AuthServiceLoginTest {

    @Test
    void Google_로_가입해_비밀번호가_없는_회원은_비밀번호_로그인이_실패한다() {
        MemberMapper memberMapper = mock(MemberMapper.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(memberMapper.findByEmail("user@gmail.com")).thenReturn(Member.builder()
                .memberId(10L).email("user@gmail.com").password(null).provider(Member.PROVIDER_GOOGLE)
                .providerId("sub-1").status(Member.STATUS_ACTIVE).build());
        AuthService authService = new AuthService(memberMapper, passwordEncoder, mock(JwtTokenProvider.class),
                mock(EmailVerificationService.class));

        assertThatThrownBy(() -> authService.login(new LoginRequest("user@gmail.com", "any-password")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_FAILED);
        // 비밀번호가 없으므로 BCrypt 비교 자체를 하지 않는다.
        verify(passwordEncoder, never()).matches(any(), any());
    }
}
