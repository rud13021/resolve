package com.ssafy.resolve.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.dto.MemberSearchResponse;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 회원 검색 (GET /api/members/search). DB 없이 모킹한다. */
class MemberSearchTest {

    private MemberMapper memberMapper;
    private MemberService memberService;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        memberService = new MemberService(memberMapper, mock(FollowMapper.class), mock(PasswordEncoder.class));
    }

    @Test
    void 검색어가_2자_미만이면_keyword_필드_오류다() {
        for (String keyword : new String[] {null, "", "  ", "수", " 수 "}) {
            assertThatThrownBy(() -> memberService.searchMembers(keyword, null, 0, 20))
                    .as(String.valueOf(keyword))
                    .isInstanceOf(BusinessException.class)
                    .satisfies(e -> {
                        BusinessException be = (BusinessException) e;
                        assertThat(be.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                        assertThat(be.getField()).isEqualTo("keyword");
                    });
        }
        verify(memberMapper, never()).searchByNickname(any(), any(), any(), anyInt(), anyLong());
    }

    @Test
    void 앞뒤_공백을_떼고_로그인한_회원을_기준으로_검색한다() {
        MemberSearchResponse row = new MemberSearchResponse(2L, "수학왕", "고등학교", "1학년", 3, true, true);
        when(memberMapper.searchByNickname("수학", "수학", 1L, 20, 20L)).thenReturn(List.of(row));
        when(memberMapper.countByNickname("수학")).thenReturn(21L);

        PageResponse<MemberSearchResponse> result = memberService.searchMembers("  수학 ", 1L, 1, 20);

        assertThat(result.content()).containsExactly(row);
        assertThat(result.totalElements()).isEqualTo(21L);
        assertThat(result.totalPages()).isEqualTo(2);
    }

    @Test
    void 비로그인이면_viewerId_를_null_로_넘기고_크기는_100_으로_제한한다() {
        memberService.searchMembers("수학", null, -1, 1000);

        verify(memberMapper).searchByNickname("수학", "수학", null, MemberService.MAX_PAGE_SIZE, 0L);
    }

    @Test
    void LIKE_특수문자는_글자_그대로_찾도록_이스케이프한다() {
        memberService.searchMembers("50%_a\\b", null, 0, 20);

        verify(memberMapper).searchByNickname("50%_a\\b", "50\\%\\_a\\\\b", null, 20, 0L);
        verify(memberMapper).countByNickname("50\\%\\_a\\\\b");
    }
}
