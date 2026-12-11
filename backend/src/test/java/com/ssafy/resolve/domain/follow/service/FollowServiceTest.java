package com.ssafy.resolve.domain.follow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.dto.FollowListResponse;
import com.ssafy.resolve.domain.follow.dto.FollowMemberResponse;
import com.ssafy.resolve.domain.follow.dto.FollowType;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/** F1311 팔로우 — 팔로우 규칙 · 목록(내 것 / 다른 회원) · 페이징. DB 없이 모킹한다. */
class FollowServiceTest {

    private static final Long ME = 1L;
    private static final Long OTHER = 2L;

    private FollowMapper followMapper;
    private MemberMapper memberMapper;
    private MemberService memberService;
    private FollowService followService;

    @BeforeEach
    void setUp() {
        followMapper = mock(FollowMapper.class);
        memberMapper = mock(MemberMapper.class);
        memberService = mock(MemberService.class);
        followService = new FollowService(followMapper, memberMapper, memberService);
    }

    private void member(Long id, String status) {
        when(memberMapper.findById(id)).thenReturn(Member.builder().memberId(id).status(status).build());
    }

    private static FollowMemberResponse row(Long id, boolean followedByMe) {
        return new FollowMemberResponse(id, "회원" + id, "고등학교", "1학년", followedByMe, LocalDateTime.now());
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ── 팔로우 규칙 ──

    @Test
    void 자기_자신은_팔로우할_수_없다() {
        assertError(() -> followService.follow(ME, ME), ErrorCode.CANNOT_FOLLOW_SELF);
        verify(followMapper, never()).insert(anyLong(), anyLong());
    }

    @Test
    void 이미_팔로우한_회원은_다시_팔로우할_수_없다() {
        member(OTHER, Member.STATUS_ACTIVE);
        when(followMapper.exists(ME, OTHER)).thenReturn(true);

        assertError(() -> followService.follow(ME, OTHER), ErrorCode.ALREADY_FOLLOWING);
        verify(followMapper, never()).insert(anyLong(), anyLong());
    }

    @Test
    void 동시에_두_번_요청돼_UNIQUE_키에_걸려도_중복_팔로우로_응답한다() {
        member(OTHER, Member.STATUS_ACTIVE);
        when(followMapper.insert(ME, OTHER)).thenThrow(new DuplicateKeyException("uk_follow_pair"));

        assertError(() -> followService.follow(ME, OTHER), ErrorCode.ALREADY_FOLLOWING);
    }

    @Test
    void 탈퇴한_회원이나_없는_회원은_팔로우할_수_없다() {
        member(OTHER, Member.STATUS_INACTIVE);

        assertError(() -> followService.follow(ME, OTHER), ErrorCode.MEMBER_NOT_FOUND);
        assertError(() -> followService.follow(ME, 99L), ErrorCode.MEMBER_NOT_FOUND);
        verify(followMapper, never()).insert(anyLong(), anyLong());
    }

    @Test
    void 활성_회원은_팔로우된다() {
        member(OTHER, Member.STATUS_ACTIVE);

        followService.follow(ME, OTHER);

        verify(followMapper).insert(ME, OTHER);
    }

    // ── 다른 회원의 목록 ──

    @Test
    void 다른_회원의_목록은_로그인한_나를_기준으로_followedByMe_를_계산한다() {
        member(OTHER, Member.STATUS_ACTIVE);
        when(followMapper.findFollowers(OTHER, ME, 20, 0L)).thenReturn(List.of(row(3L, true), row(4L, false)));
        when(followMapper.countFollowers(OTHER)).thenReturn(2L);
        when(followMapper.countFollowings(OTHER)).thenReturn(5L);

        FollowListResponse response = followService.getFollows(OTHER, ME, FollowType.FOLLOWER, 0, 20);

        assertThat(response.type()).isEqualTo("follower");
        assertThat(response.followerCount()).isEqualTo(2L);
        assertThat(response.followingCount()).isEqualTo(5L);
        assertThat(response.members().content()).extracting(FollowMemberResponse::followedByMe)
                .containsExactly(true, false);
        // viewerId 로 대상 회원이 아니라 로그인한 나를 넘긴다.
        verify(followMapper).findFollowers(OTHER, ME, 20, 0L);
    }

    @Test
    void 비로그인으로_다른_회원의_목록을_보면_viewerId_를_null_로_넘긴다() {
        member(OTHER, Member.STATUS_ACTIVE);

        followService.getFollows(OTHER, null, FollowType.FOLLOWING, 0, 20);

        verify(followMapper).findFollowings(eq(OTHER), isNull(), eq(20), eq(0L));
    }

    @Test
    void 대상_회원이_탈퇴했거나_없으면_목록은_404_다() {
        member(OTHER, Member.STATUS_INACTIVE);

        assertError(() -> followService.getFollows(OTHER, ME, FollowType.FOLLOWING, 0, 20),
                ErrorCode.MEMBER_NOT_FOUND);
        assertError(() -> followService.getFollows(99L, null, FollowType.FOLLOWER, 0, 20),
                ErrorCode.MEMBER_NOT_FOUND);
        verify(followMapper, never()).findFollowings(anyLong(), anyLong(), anyInt(), anyLong());
    }

    @Test
    void 내_목록은_나를_viewerId_로_넘긴다() {
        followService.getMyFollows(ME, FollowType.FOLLOWER, 0, 20);

        verify(memberService).getActiveMember(ME);
        verify(followMapper).findFollowers(ME, ME, 20, 0L);
    }

    // ── 페이징 ──

    @Test
    void 페이지와_크기로_offset_을_계산하고_종류에_맞는_개수로_페이지_정보를_만든다() {
        member(OTHER, Member.STATUS_ACTIVE);
        when(followMapper.countFollowings(OTHER)).thenReturn(45L);
        when(followMapper.countFollowers(OTHER)).thenReturn(3L);
        when(followMapper.findFollowings(OTHER, ME, 20, 40L)).thenReturn(List.of(row(9L, false)));

        FollowListResponse response = followService.getFollows(OTHER, ME, FollowType.FOLLOWING, 2, 20);

        assertThat(response.members().page()).isEqualTo(2);
        assertThat(response.members().size()).isEqualTo(20);
        assertThat(response.members().totalElements()).isEqualTo(45L);
        assertThat(response.members().totalPages()).isEqualTo(3);
        assertThat(response.members().hasNext()).isFalse();
        assertThat(response.members().content()).hasSize(1);
    }

    @Test
    void 크기는_1_에서_100_사이로_맞추고_음수_페이지는_0_으로_본다() {
        followService.getMyFollows(ME, FollowType.FOLLOWING, -3, 500);
        verify(followMapper).findFollowings(ME, ME, FollowService.MAX_PAGE_SIZE, 0L);

        followService.getMyFollows(ME, FollowType.FOLLOWER, 1, 0);
        verify(followMapper).findFollowers(ME, ME, 1, 1L);
    }

    // ── 팔로워 삭제 ──

    @Test
    void 나를_팔로우한_회원을_팔로워에서_뺀다() {
        when(followMapper.delete(OTHER, ME)).thenReturn(1);

        followService.removeFollower(ME, OTHER);

        // follower_id = 상대, following_id = 나 인 관계를 지운다.
        verify(followMapper).delete(OTHER, ME);
    }

    @Test
    void 팔로우_관계가_없으면_팔로워_삭제는_404_다() {
        when(followMapper.delete(OTHER, ME)).thenReturn(0);

        assertError(() -> followService.removeFollower(ME, OTHER), ErrorCode.FOLLOW_NOT_FOUND);
    }
}
