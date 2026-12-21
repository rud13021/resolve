package com.ssafy.resolve.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.report.dto.ProblemReport;
import com.ssafy.resolve.domain.report.dto.ProblemReportRequest;
import com.ssafy.resolve.domain.report.dto.Report;
import com.ssafy.resolve.domain.report.dto.ReportProperties;
import com.ssafy.resolve.domain.report.dto.ReportReasonType;
import com.ssafy.resolve.domain.report.dto.ReportRequest;
import com.ssafy.resolve.domain.report.dto.ReportTargetType;
import com.ssafy.resolve.domain.report.mapper.ReportMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

/** 게시글 · 댓글 신고, 문제 오류 신고 (F1323, F1325). 매퍼는 모킹한다. */
class ReportServiceTest {

    private static final Long ME = 1L;
    private static final Long WRITER = 2L;

    private ReportMapper reportMapper;
    private BoardMapper boardMapper;
    private CommentMapper commentMapper;
    private AdminBoardMapper adminBoardMapper;
    private ReportService service;

    @BeforeEach
    void setUp() {
        reportMapper = mock(ReportMapper.class);
        boardMapper = mock(BoardMapper.class);
        commentMapper = mock(CommentMapper.class);
        adminBoardMapper = mock(AdminBoardMapper.class);
        service = new ReportService(reportMapper, boardMapper, commentMapper, adminBoardMapper,
                mock(MemberService.class), new ReportProperties(5));
        doAnswer(inv -> {
            inv.<Report>getArgument(0).setReportId(77L);
            return null;
        }).when(reportMapper).insert(any());
    }

    private static Board board(Long id, Long writer, boolean hidden) {
        return Board.builder().boardId(id).memberId(writer).hidden(hidden).build();
    }

    private static ReportRequest request(ReportTargetType type, Long id) {
        return new ReportRequest(type, id, ReportReasonType.SPAM, "  광고 링크  ");
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 게시글을_신고하면_사유를_다듬어_저장하고_ID를_돌려준다() {
        when(boardMapper.findById(10L)).thenReturn(board(10L, WRITER, false));
        when(reportMapper.countPending("BOARD", 10L)).thenReturn(1L);

        Long id = service.report(ME, request(ReportTargetType.BOARD, 10L));

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportMapper).insert(captor.capture());
        assertThat(id).isEqualTo(77L);
        assertThat(captor.getValue().getTargetType()).isEqualTo("BOARD");
        assertThat(captor.getValue().getReasonType()).isEqualTo("SPAM");
        assertThat(captor.getValue().getReasonDetail()).isEqualTo("광고 링크");
        verify(adminBoardMapper, never()).updateBoardHidden(anyLong(), anyBoolean());
    }

    @Test
    void 내_글은_400_이미_신고했으면_409() {
        when(boardMapper.findById(10L)).thenReturn(board(10L, ME, false));
        assertError(() -> service.report(ME, request(ReportTargetType.BOARD, 10L)), ErrorCode.REPORT_OWN_CONTENT);

        when(boardMapper.findById(11L)).thenReturn(board(11L, WRITER, false));
        when(reportMapper.existsByReporter(ME, "BOARD", 11L)).thenReturn(true);
        assertError(() -> service.report(ME, request(ReportTargetType.BOARD, 11L)), ErrorCode.REPORT_DUPLICATE);
        verify(reportMapper, never()).insert(any());
    }

    @Test
    void 동시에_두_번_들어와_UNIQUE_에_걸려도_409() {
        when(boardMapper.findById(10L)).thenReturn(board(10L, WRITER, false));
        doThrow(new DuplicateKeyException("dup")).when(reportMapper).insert(any());

        assertError(() -> service.report(ME, request(ReportTargetType.BOARD, 10L)), ErrorCode.REPORT_DUPLICATE);
    }

    @Test
    void 숨긴_글과_그_글의_댓글은_404_숨긴_댓글은_409() {
        when(boardMapper.findById(10L)).thenReturn(board(10L, WRITER, true));
        assertError(() -> service.report(ME, request(ReportTargetType.BOARD, 10L)), ErrorCode.BOARD_NOT_FOUND);

        when(commentMapper.findById(5L)).thenReturn(Comment.builder().commentId(5L).boardId(10L).memberId(WRITER).build());
        assertError(() -> service.report(ME, request(ReportTargetType.COMMENT, 5L)), ErrorCode.BOARD_NOT_FOUND);

        when(boardMapper.findById(12L)).thenReturn(board(12L, WRITER, false));
        when(commentMapper.findById(6L)).thenReturn(
                Comment.builder().commentId(6L).boardId(12L).memberId(WRITER).hidden(true).build());
        assertError(() -> service.report(ME, request(ReportTargetType.COMMENT, 6L)), ErrorCode.REPORT_TARGET_HIDDEN);

        assertError(() -> service.report(ME, request(ReportTargetType.COMMENT, 404L)), ErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    void 대기_중_신고가_기준에_닿으면_대상을_자동으로_숨긴다() {
        when(boardMapper.findById(12L)).thenReturn(board(12L, WRITER, false));
        when(commentMapper.findById(6L)).thenReturn(Comment.builder().commentId(6L).boardId(12L).memberId(WRITER).build());
        when(reportMapper.countPending("COMMENT", 6L)).thenReturn(5L);
        when(reportMapper.countPending("BOARD", 12L)).thenReturn(4L);

        service.report(ME, request(ReportTargetType.COMMENT, 6L));
        service.report(ME, request(ReportTargetType.BOARD, 12L));

        verify(adminBoardMapper).updateCommentHidden(6L, true);
        verify(adminBoardMapper, never()).updateBoardHidden(anyLong(), anyBoolean());
    }

    @Test
    void 기준이_0이면_자동_숨김을_하지_않는다() {
        service = new ReportService(reportMapper, boardMapper, commentMapper, adminBoardMapper,
                mock(MemberService.class), new ReportProperties(0));
        when(boardMapper.findById(10L)).thenReturn(board(10L, WRITER, false));
        when(reportMapper.countPending("BOARD", 10L)).thenReturn(100L);

        service.report(ME, request(ReportTargetType.BOARD, 10L));

        verify(adminBoardMapper, never()).updateBoardHidden(anyLong(), anyBoolean());
    }

    @Test
    void 문제_오류_신고는_없는_문제_404_처리_중인_내_신고가_있으면_409() {
        ProblemReportRequest request = new ProblemReportRequest("  정답이 ③ 이 아니라 ④ 입니다. ");
        assertError(() -> service.reportProblem(ME, 9L, request), ErrorCode.PROBLEM_NOT_FOUND);

        when(boardMapper.existsProblem(9L)).thenReturn(true);
        when(reportMapper.existsPendingProblemReport(ME, 9L)).thenReturn(true);
        assertError(() -> service.reportProblem(ME, 9L, request), ErrorCode.PROBLEM_REPORT_DUPLICATE);

        when(reportMapper.existsPendingProblemReport(ME, 9L)).thenReturn(false);
        service.reportProblem(ME, 9L, request);
        ArgumentCaptor<ProblemReport> captor = ArgumentCaptor.forClass(ProblemReport.class);
        verify(reportMapper).insertProblemReport(captor.capture());
        assertThat(captor.getValue().getReason()).isEqualTo("정답이 ③ 이 아니라 ④ 입니다.");
    }
}
