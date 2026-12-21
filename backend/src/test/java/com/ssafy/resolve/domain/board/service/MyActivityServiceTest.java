package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.MyActivitySummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyBoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyCommentResponse;
import com.ssafy.resolve.domain.board.dto.MyCommentRow;
import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.board.mapper.BoardLikeMapper;
import com.ssafy.resolve.domain.board.mapper.MyActivityMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 마이페이지 내 글 · 댓글 · 활동 수. 매퍼는 모킹한다. (DB 없이) */
class MyActivityServiceTest {

    private static final Long ME = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 10, 0);

    private MyActivityMapper myActivityMapper;
    private BoardLikeMapper boardLikeMapper;
    private MyActivityService service;

    @BeforeEach
    void setUp() {
        myActivityMapper = mock(MyActivityMapper.class);
        boardLikeMapper = mock(BoardLikeMapper.class);
        service = new MyActivityService(myActivityMapper, boardLikeMapper, mock(MemberService.class));
    }

    private static MyBoardSummaryResponse board(long id, boolean hidden) {
        return new MyBoardSummaryResponse(id, "FREE", "글 " + id, null,
                new WriterResponse(ME, "나", false), 0, 0, 0, NOW, hidden);
    }

    @Test
    void 내_글_목록은_숨긴_글도_포함하고_hidden_을_그대로_내려_준다() {
        when(myActivityMapper.findMyBoards(ME, null, 10, 0L)).thenReturn(List.of(board(2, true), board(1, false)));
        when(myActivityMapper.countMyBoards(ME, null)).thenReturn(2L);

        PageResponse<MyBoardSummaryResponse> result = service.getMyBoards(ME, null, 0, 10);

        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.content()).extracting(MyBoardSummaryResponse::hidden).containsExactly(true, false);
    }

    @Test
    void 내_글_목록의_페이지_크기는_100_으로_제한하고_음수_페이지는_0_으로_본다() {
        when(myActivityMapper.countMyBoards(ME, "QUESTION")).thenReturn(0L);

        PageResponse<MyBoardSummaryResponse> result = service.getMyBoards(ME, BoardType.QUESTION, -3, 1000);

        verify(myActivityMapper).findMyBoards(ME, "QUESTION", MyActivityService.MAX_PAGE_SIZE, 0L);
        assertThat(result.size()).isEqualTo(100);
        assertThat(result.page()).isZero();
    }

    @Test
    void 내_글_목록은_페이지에_맞는_offset_으로_조회한다() {
        service.getMyBoards(ME, null, 2, 10);

        verify(myActivityMapper).findMyBoards(eq(ME), isNull(), eq(10), eq(20L));
    }

    @Test
    void 숨긴_댓글은_원문_대신_안내_문구로_나간다() {
        when(myActivityMapper.findMyComments(ME, 10, 0L)).thenReturn(List.of(
                new MyCommentRow(11L, "원문 비밀", true, NOW, 5L, "원글 제목", false)));
        when(myActivityMapper.countMyComments(ME)).thenReturn(1L);

        MyCommentResponse comment = service.getMyComments(ME, 0, 10).content().get(0);

        assertThat(comment.hidden()).isTrue();
        assertThat(comment.content()).isEqualTo(MyCommentResponse.HIDDEN_COMMENT_CONTENT).doesNotContain("원문");
        assertThat(comment.boardId()).isEqualTo(5L);
        assertThat(comment.boardTitle()).isEqualTo("원글 제목");
    }

    @Test
    void 원글이_숨겨지면_원글_번호와_제목을_빼고_boardHidden_을_표시한다() {
        when(myActivityMapper.findMyComments(ME, 10, 0L)).thenReturn(List.of(
                new MyCommentRow(12L, "내 댓글", false, NOW, 6L, "숨긴 원글", true)));

        MyCommentResponse comment = service.getMyComments(ME, 0, 10).content().get(0);

        assertThat(comment.boardHidden()).isTrue();
        assertThat(comment.boardId()).isNull();
        assertThat(comment.boardTitle()).isNull();
        assertThat(comment.content()).isEqualTo("내 댓글");
        assertThat(comment.hidden()).isFalse();
    }

    @Test
    void 내_댓글_목록의_페이지_크기도_100_으로_제한한다() {
        service.getMyComments(ME, 0, 500);

        verify(myActivityMapper).findMyComments(ME, 100, 0L);
    }

    @Test
    void 활동_수의_글_수는_게시판_구분_없는_내_글_목록과_같은_식으로_센다() {
        when(myActivityMapper.countMyBoards(ME, null)).thenReturn(2L);
        when(myActivityMapper.countMyComments(ME)).thenReturn(3L);
        when(myActivityMapper.sumReceivedLikes(ME)).thenReturn(4L);
        when(boardLikeMapper.countLikedBoards(ME)).thenReturn(5L);

        MyActivitySummaryResponse summary = service.getSummary(ME);

        assertThat(summary).isEqualTo(new MyActivitySummaryResponse(2, 3, 4, 5));
        verify(myActivityMapper).countMyBoards(eq(ME), isNull());
    }

    @Test
    void 페이지_크기가_0_이하면_1_로_본다() {
        service.getMyComments(ME, 0, 0);

        verify(myActivityMapper).findMyComments(eq(ME), eq(1), anyLong());
        verify(myActivityMapper).countMyComments(ME);
    }
}
