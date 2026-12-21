package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.CommentRequest;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 금칙어가 걸리면 글 · 댓글을 저장하지 않는다 (F1335). 숨긴 글 404 가 금칙어 400 보다 먼저다. */
class BoardBannedWordTest {

    private static final Long WRITER = 1L;
    private static final Long BOARD_ID = 10L;

    private BoardMapper boardMapper;
    private CommentMapper commentMapper;
    private BannedWordService bannedWordService;
    private BoardService boardService;
    private CommentService commentService;

    @BeforeEach
    void setUp() {
        boardMapper = mock(BoardMapper.class);
        commentMapper = mock(CommentMapper.class);
        bannedWordService = mock(BannedWordService.class);
        MemberService memberService = mock(MemberService.class);
        boardService = new BoardService(boardMapper, commentMapper, memberService, mock(FollowMapper.class),
                mock(CommunityImageService.class), bannedWordService);
        commentService = new CommentService(commentMapper, boardService, memberService,
                mock(CommunityImageService.class), bannedWordService);
        doThrow(new BusinessException(ErrorCode.BANNED_WORD_INCLUDED, "x", "content"))
                .when(bannedWordService).check(any(String[].class));
    }

    private static BoardRequest request() {
        return new BoardRequest(BoardType.FREE, null, "제목", "본문");
    }

    @Test
    void 글_작성에서_걸리면_저장하지_않는다() {
        assertThatThrownBy(() -> boardService.createBoard(WRITER, request()))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(ErrorCode.BANNED_WORD_INCLUDED));
        verify(bannedWordService).check("title", "제목", "content", "본문");
        verify(boardMapper, never()).insert(any());
    }

    @Test
    void 관리자_공지용_작성은_금칙어를_검사하지_않는다() {
        boardService.createBoardWithoutBannedWordCheck(WRITER, request());
        verify(bannedWordService, never()).check(any(String[].class));
        verify(boardMapper).insert(any());
    }

    @Test
    void 댓글_작성에서_걸리면_저장하지_않는다() {
        when(boardMapper.findById(BOARD_ID)).thenReturn(Board.builder().boardId(BOARD_ID).memberId(2L).build());
        assertThatThrownBy(() -> commentService.createComment(WRITER, BOARD_ID, new CommentRequest("댓글")))
                .isInstanceOf(BusinessException.class);
        verify(commentMapper, never()).insert(any());
    }

    @Test
    void 숨긴_글_수정은_금칙어보다_404가_먼저() {
        when(boardMapper.findById(BOARD_ID)).thenReturn(Board.builder().boardId(BOARD_ID).memberId(WRITER)
                .hidden(true).build());
        assertThatThrownBy(() -> boardService.updateBoard(WRITER, BOARD_ID, request()))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(ErrorCode.BOARD_NOT_FOUND));
        verify(bannedWordService, never()).check(anyString(), anyString(), anyString(), anyString());
    }
}
