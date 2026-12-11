package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberProfileUpdate;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 내 정보 수정의 학년 · 학습 목표 처리: null = 유지, 빈 값 = 지움(NULL), 그 외 = 앞뒤 공백 제거. */
class MemberServiceUpdateProfileTest {

    private MemberMapper memberMapper;
    private PasswordEncoder passwordEncoder;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        memberService = new MemberService(memberMapper, mock(FollowMapper.class), passwordEncoder);
        when(memberMapper.findById(1L)).thenReturn(Member.builder()
                .memberId(1L).nickname("닉네임").password("hash").schoolLevel("대학교").grade("4학년")
                .targetLevel("내신 1등급").status(Member.STATUS_ACTIVE).build());
    }

    private MemberProfileUpdate captureUpdate() {
        ArgumentCaptor<MemberProfileUpdate> captor = ArgumentCaptor.forClass(MemberProfileUpdate.class);
        verify(memberMapper).updateProfile(captor.capture());
        return captor.getValue();
    }

    @Test
    void 학년을_빈_값으로_보내면_NULL_로_지운다() {
        memberService.updateMe(1L, new MemberUpdateRequest(null, "고등학교", "", null, null, null, null));

        MemberProfileUpdate update = captureUpdate();
        assertThat(update.getSchoolLevel()).isEqualTo("고등학교");
        assertThat(update.isGradeChanged()).isTrue();
        assertThat(update.getGrade()).isNull();
    }

    @Test
    void 학년을_보내지_않으면_학년은_바꾸지_않는다() {
        memberService.updateMe(1L, new MemberUpdateRequest("새닉네임", null, null, null, null, null, null));

        MemberProfileUpdate update = captureUpdate();
        assertThat(update.isGradeChanged()).isFalse();
        assertThat(update.isTargetLevelChanged()).isFalse();
    }

    @Test
    void 학습_목표를_공백만_보내면_NULL_로_지운다() {
        memberService.updateMe(1L, new MemberUpdateRequest(null, null, null, "   ", null, null, null));

        MemberProfileUpdate update = captureUpdate();
        assertThat(update.isTargetLevelChanged()).isTrue();
        assertThat(update.getTargetLevel()).isNull();
        assertThat(update.isGradeChanged()).isFalse();
    }

    @Test
    void 학년과_학습_목표는_앞뒤_공백을_빼고_저장한다() {
        memberService.updateMe(1L, new MemberUpdateRequest(null, null, " 2학년 ", "  수능 1등급 ", null, null, null));

        MemberProfileUpdate update = captureUpdate();
        assertThat(update.getGrade()).isEqualTo("2학년");
        assertThat(update.getTargetLevel()).isEqualTo("수능 1등급");
    }

    @Test
    void 비밀번호만_바꾸면_프로필은_수정하지_않는다() {
        when(passwordEncoder.matches("current-pw", "hash")).thenReturn(true);
        when(passwordEncoder.encode("password1!")).thenReturn("new-hash");

        memberService.updateMe(1L, new MemberUpdateRequest(null, null, null, null, null, "current-pw", "password1!"));

        verify(memberMapper).updatePassword(1L, "new-hash");
        verify(memberMapper, never()).updateProfile(any());
    }
}
