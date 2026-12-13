package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberProfileResponse;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 공개 프로필의 followedByMe · followsMe (맞팔로우 배지). DB 없이 모킹한다. */
class MemberProfileFollowTest {

    private static final Long ME = 1L;
    private static final Long TARGET = 2L;

    private FollowMapper followMapper;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        MemberMapper memberMapper = mock(MemberMapper.class);
        followMapper = mock(FollowMapper.class);
        memberService = new MemberService(memberMapper, followMapper, mock(PasswordEncoder.class));
        when(memberMapper.findById(TARGET)).thenReturn(
                Member.builder().memberId(TARGET).nickname("상대").status(Member.STATUS_ACTIVE).build());
    }

    @Test
    void 서로_팔로우하면_followedByMe_와_followsMe_가_모두_true_다() {
        when(followMapper.exists(ME, TARGET)).thenReturn(true);
        when(followMapper.exists(TARGET, ME)).thenReturn(true);

        MemberProfileResponse profile = memberService.getProfile(TARGET, ME);

        assertThat(profile.followedByMe()).isTrue();
        assertThat(profile.followsMe()).isTrue();
    }

    @Test
    void 상대만_나를_팔로우하면_followsMe_만_true_다() {
        when(followMapper.exists(TARGET, ME)).thenReturn(true);

        MemberProfileResponse profile = memberService.getProfile(TARGET, ME);

        assertThat(profile.followedByMe()).isFalse();
        assertThat(profile.followsMe()).isTrue();
    }

    @Test
    void 비로그인이면_팔로우_관계를_조회하지_않고_모두_false_다() {
        MemberProfileResponse profile = memberService.getProfile(TARGET, null);

        assertThat(profile.followedByMe()).isFalse();
        assertThat(profile.followsMe()).isFalse();
        verify(followMapper, never()).exists(anyLong(), anyLong());
    }
}
