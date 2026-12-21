package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardLikeResponse;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.BoardLikeMapper;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;

/** F1314 게시글 좋아요 — 좋아요 · 취소 규칙과 내가 좋아요한 글. DB 없이 모킹한다. */
class BoardLikeServiceTest {

    private static final Long ME = 1L;
    private static final Long WRITER = 2L;
    private static final Long BOARD_ID = 10L;

    private BoardMapper boardMapper;
    private BoardLikeMapper boardLikeMapper;
    private MemberService memberService;
    private BoardLikeService boardLikeService;

    @BeforeEach
    void setUp() {
        boardMapper = mock(BoardMapper.class);
        boardLikeMapper = mock(BoardLikeMapper.class);
        memberService = mock(MemberService.class);
        BoardService boardService = new BoardService(boardMapper, mock(CommentMapper.class), memberService,
                mock(FollowMapper.class), mock(CommunityImageService.class),
                mock(BannedWordService.class));
        boardLikeService = new BoardLikeService(boardLikeMapper, boardService, memberService);
    }

    private void board(Long writerId, boolean hidden) {
        when(boardMapper.findById(BOARD_ID))
                .thenReturn(Board.builder().boardId(BOARD_ID).memberId(writerId).hidden(hidden).build());
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ── 좋아요 ──

    @Test
    void 좋아요하면_저장_후_다시_센_좋아요_수를_돌려준다() {
        board(WRITER, false);
        when(boardLikeMapper.countByBoardId(BOARD_ID)).thenReturn(4);

        BoardLikeResponse response = boardLikeService.like(ME, BOARD_ID);

        assertThat(response.liked()).isTrue();
        assertThat(response.likeCount()).isEqualTo(4);
        verify(memberService).getActiveMember(ME);
        verify(boardLikeMapper).insert(BOARD_ID, ME);
    }

    @Test
    void 내_글에도_좋아요할_수_있다() {
        board(ME, false);
        when(boardLikeMapper.countByBoardId(BOARD_ID)).thenReturn(1);

        assertThat(boardLikeService.like(ME, BOARD_ID)).isEqualTo(new BoardLikeResponse(true, 1));
    }

    @Test
    void 이미_좋아요한_글은_409_다() {
        board(WRITER, false);
        when(boardLikeMapper.exists(BOARD_ID, ME)).thenReturn(true);

        assertError(() -> boardLikeService.like(ME, BOARD_ID), ErrorCode.ALREADY_LIKED);
        assertThat(ErrorCode.ALREADY_LIKED.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        // 화면이 BOARD_NOT_FOUND 등과 구분해 상태를 맞추도록 data.code 로 내려 준다.
        assertThat(ErrorCode.ALREADY_LIKED.isCodeExposed()).isTrue();
        verify(boardLikeMapper, never()).insert(anyLong(), anyLong());
    }

    @Test
    void 동시에_두_번_요청돼_UNIQUE_위반이_나면_409_로_바꾼다() {
        board(WRITER, false);
        doThrow(new DuplicateKeyException("uk_board_like")).when(boardLikeMapper).insert(BOARD_ID, ME);

        assertError(() -> boardLikeService.like(ME, BOARD_ID), ErrorCode.ALREADY_LIKED);
    }

    @Test
    void 숨긴_글_없는_글은_좋아요할_수_없다_404() {
        board(WRITER, true);
        assertError(() -> boardLikeService.like(ME, BOARD_ID), ErrorCode.BOARD_NOT_FOUND);

        assertError(() -> boardLikeService.like(ME, 999L), ErrorCode.BOARD_NOT_FOUND);
        verify(boardLikeMapper, never()).insert(anyLong(), anyLong());
    }

    @Test
    void 정지_탈퇴_회원은_게시글_작성처럼_거절한다() {
        when(memberService.getActiveMember(ME)).thenThrow(new BusinessException(ErrorCode.INACTIVE_MEMBER));

        assertError(() -> boardLikeService.like(ME, BOARD_ID), ErrorCode.INACTIVE_MEMBER);
        assertError(() -> boardLikeService.unlike(ME, BOARD_ID), ErrorCode.INACTIVE_MEMBER);
        verify(boardLikeMapper, never()).insert(anyLong(), anyLong());
        verify(boardLikeMapper, never()).delete(anyLong(), anyLong());
    }

    // ── 취소 ──

    @Test
    void 좋아요를_취소하면_다시_센_좋아요_수를_돌려준다() {
        board(WRITER, false);
        when(boardLikeMapper.delete(BOARD_ID, ME)).thenReturn(1);
        when(boardLikeMapper.countByBoardId(BOARD_ID)).thenReturn(2);

        assertThat(boardLikeService.unlike(ME, BOARD_ID)).isEqualTo(new BoardLikeResponse(false, 2));
    }

    @Test
    void 좋아요하지_않은_글을_취소하면_404_다() {
        board(WRITER, false);
        when(boardLikeMapper.delete(BOARD_ID, ME)).thenReturn(0);

        assertError(() -> boardLikeService.unlike(ME, BOARD_ID), ErrorCode.LIKE_NOT_FOUND);
        assertThat(ErrorCode.LIKE_NOT_FOUND.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ErrorCode.LIKE_NOT_FOUND.isCodeExposed()).isTrue();
    }

    @Test
    void 숨긴_글_없는_글은_취소도_404_다() {
        board(WRITER, true);
        assertError(() -> boardLikeService.unlike(ME, BOARD_ID), ErrorCode.BOARD_NOT_FOUND);

        assertError(() -> boardLikeService.unlike(ME, 999L), ErrorCode.BOARD_NOT_FOUND);
        verify(boardLikeMapper, never()).delete(anyLong(), anyLong());
    }

    // ── 내가 좋아요한 글 ──

    @Test
    void 내가_좋아요한_글을_페이지로_돌려준다() {
        BoardSummaryResponse row = new BoardSummaryResponse(BOARD_ID, "FREE", "제목", null,
                new WriterResponse(WRITER, "작성자", false), 3, 1, 5, LocalDateTime.now());
        when(boardLikeMapper.findLikedBoards(ME, 10, 10L)).thenReturn(List.of(row));
        when(boardLikeMapper.countLikedBoards(ME)).thenReturn(11L);

        PageResponse<BoardSummaryResponse> page = boardLikeService.getMyLikedBoards(ME, 1, 10);

        assertThat(page.content()).containsExactly(row);
        assertThat(page.totalElements()).isEqualTo(11L);
        assertThat(page.hasNext()).isFalse();
        verify(memberService).getActiveMember(ME);
    }

    @Test
    void 페이지_크기는_1_100_사이로_맞춘다() {
        boardLikeService.getMyLikedBoards(ME, -3, 1000);
        verify(boardLikeMapper).findLikedBoards(ME, 100, 0L);
    }
}
