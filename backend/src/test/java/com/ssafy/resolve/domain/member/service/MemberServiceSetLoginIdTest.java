package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.LoginIdRequest;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 아이디 설정 (PUT /api/members/me/login-id). 아이디 없는 회원이 한 번만 정할 수 있다. DB 없이 모킹한다. */
class MemberServiceSetLoginIdTest {

    private MemberMapper memberMapper;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        memberService = new MemberService(memberMapper, mock(FollowMapper.class), mock(PasswordEncoder.class));
    }

    private Member.MemberBuilder member() {
        return Member.builder().memberId(1L).email("old@resolve.com").password("hash")
                .provider(Member.PROVIDER_LOCAL).status(Member.STATUS_ACTIVE);
    }

    @Test
    void 아이디가_없는_회원은_아이디를_정할_수_있다() {
        when(memberMapper.findById(1L)).thenReturn(member().build(), member().loginId("user01").build());
        when(memberMapper.updateLoginId(1L, "user01")).thenReturn(1);

        assertThat(memberService.setLoginId(1L, "user01").loginId()).isEqualTo("user01");
        verify(memberMapper).updateLoginId(1L, "user01");
    }

    @Test
    void 이미_아이디가_있으면_바꿀_수_없다() {
        when(memberMapper.findById(1L)).thenReturn(member().loginId("first01").build());

        assertThatThrownBy(() -> memberService.setLoginId(1L, "user01"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_ID_ALREADY_SET);
        verify(memberMapper, never()).updateLoginId(anyLong(), anyString());
    }

    @Test
    void 다른_회원이_쓰는_아이디는_409_이고_필드는_loginId_다() {
        when(memberMapper.findById(1L)).thenReturn(member().build());
        when(memberMapper.existsByLoginId("user01")).thenReturn(true);

        assertThatThrownBy(() -> memberService.setLoginId(1L, "user01"))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_LOGIN_ID);
        assertThat(ErrorCode.DUPLICATE_LOGIN_ID.getField()).isEqualTo("loginId");
        verify(memberMapper, never()).updateLoginId(anyLong(), anyString());
    }

    @Test
    void Google_로_가입해_비밀번호가_없는_회원은_설정할_수_없다() {
        when(memberMapper.findById(1L)).thenReturn(
                member().password(null).provider(Member.PROVIDER_GOOGLE).providerId("sub-1").build());

        assertThatThrownBy(() -> memberService.setLoginId(1L, "user01"))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_ID_NOT_ALLOWED);
        verify(memberMapper, never()).updateLoginId(anyLong(), anyString());
    }

    @Test
    void 저장_직전에_다른_요청이_먼저_정했으면_이미_설정됨으로_답한다() {
        when(memberMapper.findById(1L)).thenReturn(member().build());
        when(memberMapper.updateLoginId(1L, "user01")).thenReturn(0);

        assertThatThrownBy(() -> memberService.setLoginId(1L, "user01"))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_ID_ALREADY_SET);
    }

    @Test
    void 탈퇴한_회원은_설정할_수_없다() {
        when(memberMapper.findById(1L)).thenReturn(member().status(Member.STATUS_INACTIVE).build());

        assertThatThrownBy(() -> memberService.setLoginId(1L, "user01"))
                .extracting("errorCode").isEqualTo(ErrorCode.INACTIVE_MEMBER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1user", "User01", "user-01", "user@resolve.com", "abcdefghij01234567890"})
    void 요청의_아이디_규칙은_가입과_같다(String loginId) {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        assertThat(validator.validate(new LoginIdRequest(loginId)))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.getPropertyPath().toString()).isEqualTo("loginId");
                    assertThat(v.getMessage()).isEqualTo(Member.LOGIN_ID_MESSAGE);
                });
        assertThat(validator.validate(new LoginIdRequest("user01"))).isEmpty();
    }
}
