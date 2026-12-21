package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 회원 탈퇴의 본인 확인. MemberMapper · PasswordEncoder 는 모킹한다. */
class MemberServiceWithdrawTest {

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        memberService = new MemberService(memberMapper, mock(FollowMapper.class), passwordEncoder);
        when(memberMapper.findById(1L)).thenReturn(Member.builder()
                .memberId(1L).nickname("이메일회원").password("hash").status(Member.STATUS_ACTIVE).build());
        when(memberMapper.findById(2L)).thenReturn(Member.builder()
                .memberId(2L).nickname("구글회원").password(null).provider(Member.PROVIDER_GOOGLE)
                .status(Member.STATUS_ACTIVE).build());
        when(passwordEncoder.matches("right-pw", "hash")).thenReturn(true);
    }

    @Test
    void 비밀번호가_맞으면_탈퇴한다() {
        memberService.withdraw(1L, "right-pw");

        verify(memberMapper).updateStatus(1L, Member.STATUS_INACTIVE);
    }

    @Test
    void 비밀번호가_틀리면_거절하고_상태를_바꾸지_않는다() {
        assertThatThrownBy(() -> memberService.withdraw(1L, "wrong-pw"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_MISMATCH);
        verify(memberMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void 비밀번호가_비었으면_거절하고_상태를_바꾸지_않는다() {
        for (String blank : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> memberService.withdraw(1L, blank))
                    .extracting("errorCode").isEqualTo(ErrorCode.CURRENT_PASSWORD_REQUIRED);
        }
        verify(memberMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void 비밀번호가_72바이트를_넘으면_비교하지_않고_불일치로_거절한다() {
        String tooLong = "가".repeat(25); // 75바이트

        assertThatThrownBy(() -> memberService.withdraw(1L, tooLong))
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_MISMATCH);
        verify(passwordEncoder, never()).matches(tooLong, "hash");
        verify(memberMapper, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void Google_회원은_비밀번호_없이_탈퇴한다() {
        memberService.withdraw(2L, null);

        verify(memberMapper).updateStatus(2L, Member.STATUS_INACTIVE);
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void 이미_탈퇴한_회원은_INACTIVE_MEMBER_로_거절한다() {
        when(memberMapper.findById(3L)).thenReturn(Member.builder()
                .memberId(3L).nickname("탈퇴").password("hash").status(Member.STATUS_INACTIVE).build());

        assertThatThrownBy(() -> memberService.withdraw(3L, "right-pw"))
                .extracting("errorCode").isEqualTo(ErrorCode.INACTIVE_MEMBER);
        verify(memberMapper, never()).updateStatus(anyLong(), anyString());
    }
}
