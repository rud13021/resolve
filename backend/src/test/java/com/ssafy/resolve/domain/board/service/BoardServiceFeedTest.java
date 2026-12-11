package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

/** 커뮤니티 "팔로잉" 피드 (GET /api/boards?following=true). DB 없이 모킹한다. */
class BoardServiceFeedTest {

    private BoardMapper boardMapper;
    private BoardService boardService;

    @BeforeEach
    void setUp() {
        boardMapper = mock(BoardMapper.class);
        boardService = new BoardService(boardMapper, mock(CommentMapper.class), mock(MemberService.class),
                mock(FollowMapper.class));
        when(boardMapper.findAll(any())).thenReturn(List.of());
    }

    private BoardSearchCondition capturedCondition() {
        ArgumentCaptor<BoardSearchCondition> captor = ArgumentCaptor.forClass(BoardSearchCondition.class);
        verify(boardMapper).findAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void 팔로잉_피드는_비로그인이면_401_이다() {
        assertThatThrownBy(() -> boardService.getBoards(null, null, null, true, null, 0, 20))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(ErrorCode.UNAUTHORIZED.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(boardMapper, never()).findAll(any());
    }

    @Test
    void 팔로잉_피드는_로그인한_회원을_followerId_로_넘기고_다른_조건과_함께_쓴다() {
        boardService.getBoards(BoardType.QUESTION, null, " 미분 ", true, 1L, 2, 10);

        BoardSearchCondition condition = capturedCondition();
        assertThat(condition.followerId()).isEqualTo(1L);
        assertThat(condition.boardType()).isEqualTo("QUESTION");
        assertThat(condition.keyword()).isEqualTo("미분");
        assertThat(condition.offset()).isEqualTo(20L);
    }

    @Test
    void following_이_아니면_로그인해도_전체_글을_본다() {
        boardService.getBoards(null, null, null, false, 1L, 0, 20);

        assertThat(capturedCondition().followerId()).isNull();
    }
}
