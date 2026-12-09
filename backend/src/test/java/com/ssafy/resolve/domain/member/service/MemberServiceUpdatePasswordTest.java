package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 내 정보 수정의 비밀번호 처리 (QA 항목 E). MemberMapper · PasswordEncoder 는 모킹한다. */
class MemberServiceUpdatePasswordTest {

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        memberService = new MemberService(memberMapper, mock(FollowMapper.class), passwordEncoder);
        when(memberMapper.findById(1L)).thenReturn(Member.builder()
                .memberId(1L).nickname("닉네임").password("hash").status(Member.STATUS_ACTIVE).build());
    }

    @Test
    void 현재_비밀번호만_보내면_새_비밀번호를_요구한다() {
        MemberUpdateRequest request = new MemberUpdateRequest(null, null, null, null, null, "current-pw", null);

        assertThatThrownBy(() -> memberService.updateMe(1L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NEW_PASSWORD_REQUIRED);
        verify(memberMapper, never()).updatePassword(anyLong(), anyString());
        verify(memberMapper, never()).updateProfile(any());
    }

    @Test
    void 현재_비밀번호와_프로필을_함께_보내도_프로필을_바꾸지_않고_거절한다() {
        MemberUpdateRequest request = new MemberUpdateRequest("새닉네임", null, null, null, null, "current-pw", null);

        assertThatThrownBy(() -> memberService.updateMe(1L, request))
                .extracting("errorCode").isEqualTo(ErrorCode.NEW_PASSWORD_REQUIRED);
        verify(memberMapper, never()).updateProfile(any());
    }

    @Test
    void 비밀번호_필드_없이_프로필만_보내면_정상_수정된다() {
        memberService.updateMe(1L, new MemberUpdateRequest("새닉네임", null, null, null, null, null, null));

        verify(memberMapper).updateProfile(any());
        verify(memberMapper, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    void 새_비밀번호만_보내면_현재_비밀번호를_요구한다() {
        MemberUpdateRequest request = new MemberUpdateRequest(null, null, null, null, null, null, "password1");

        assertThatThrownBy(() -> memberService.updateMe(1L, request))
                .extracting("errorCode").isEqualTo(ErrorCode.CURRENT_PASSWORD_REQUIRED);
    }

    @Test
    void Google_로_가입해_비밀번호가_없는_회원은_비밀번호를_변경할_수_없다() {
        when(memberMapper.findById(2L)).thenReturn(Member.builder()
                .memberId(2L).nickname("구글회원").password(null).provider(Member.PROVIDER_GOOGLE)
                .status(Member.STATUS_ACTIVE).build());
        MemberUpdateRequest request = new MemberUpdateRequest(null, null, null, null, null, "anything", "password1");

        assertThatThrownBy(() -> memberService.updateMe(2L, request))
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_NOT_SET);
        verify(memberMapper, never()).updatePassword(anyLong(), anyString());
    }

    @Test
    void 현재_비밀번호와_새_비밀번호를_함께_보내면_변경한다() {
        when(passwordEncoder.matches("current-pw", "hash")).thenReturn(true);
        when(passwordEncoder.encode("password1")).thenReturn("new-hash");

        memberService.updateMe(1L, new MemberUpdateRequest(null, null, null, null, null, "current-pw", "password1"));

        verify(memberMapper).updatePassword(1L, "new-hash");
    }
}
