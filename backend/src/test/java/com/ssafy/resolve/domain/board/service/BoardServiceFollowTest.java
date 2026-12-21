package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardWithWriter;
import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 게시글과 팔로우: 상세의 writerFollowedByMe. DB 없이 모킹한다. */
class BoardServiceFollowTest {

    private static final Long BOARD_ID = 10L;
    private static final Long WRITER = 2L;
    private static final Long ME = 1L;

    private BoardMapper boardMapper;
    private FollowMapper followMapper;
    private BoardService boardService;

    @BeforeEach
    void setUp() {
        boardMapper = mock(BoardMapper.class);
        CommentMapper commentMapper = mock(CommentMapper.class);
        followMapper = mock(FollowMapper.class);
        boardService = new BoardService(boardMapper, commentMapper, mock(MemberService.class), followMapper,
                mock(CommunityImageService.class),
                mock(BannedWordService.class));
        when(commentMapper.findByBoardId(eq(BOARD_ID), any())).thenReturn(List.of());
    }

    private void board(boolean writerWithdrawn) {
        when(boardMapper.findById(BOARD_ID)).thenReturn(Board.builder().boardId(BOARD_ID).memberId(WRITER).build());
        LocalDateTime now = LocalDateTime.now();
        when(boardMapper.findDetailById(eq(BOARD_ID), any())).thenReturn(new BoardWithWriter(
                BOARD_ID, "FREE", "제목", "본문", null, new WriterResponse(WRITER, "작성자", writerWithdrawn),
                0, 0, false, now, now));
    }

    @Test
    void 작성자를_팔로우_중이면_writerFollowedByMe_가_true_다() {
        board(false);
        when(followMapper.exists(ME, WRITER)).thenReturn(true);

        assertThat(boardService.getBoard(BOARD_ID, ME).writerFollowedByMe()).isTrue();
    }

    @Test
    void 팔로우하지_않았으면_false_다() {
        board(false);

        assertThat(boardService.getBoard(BOARD_ID, ME).writerFollowedByMe()).isFalse();
    }

    @Test
    void 비로그인_내_글_탈퇴한_작성자는_팔로우를_조회하지_않고_false_다() {
        board(false);
        assertThat(boardService.getBoard(BOARD_ID, null).writerFollowedByMe()).isFalse();
        assertThat(boardService.getBoard(BOARD_ID, WRITER).writerFollowedByMe()).isFalse();

        board(true);
        assertThat(boardService.getBoard(BOARD_ID, ME).writerFollowedByMe()).isFalse();

        verify(followMapper, never()).exists(anyLong(), anyLong());
    }

    @Test
    void 상세의_좋아요_수와_likedByMe_는_로그인한_회원_기준으로_한_번에_조회한다() {
        when(boardMapper.findById(BOARD_ID)).thenReturn(Board.builder().boardId(BOARD_ID).memberId(WRITER).build());
        LocalDateTime now = LocalDateTime.now();
        when(boardMapper.findDetailById(BOARD_ID, ME)).thenReturn(new BoardWithWriter(
                BOARD_ID, "FREE", "제목", "본문", null, new WriterResponse(WRITER, "작성자", false),
                0, 3, true, now, now));

        var detail = boardService.getBoard(BOARD_ID, ME);

        assertThat(detail.likeCount()).isEqualTo(3);
        assertThat(detail.likedByMe()).isTrue();
        verify(boardMapper).findDetailById(BOARD_ID, ME);
    }
}
