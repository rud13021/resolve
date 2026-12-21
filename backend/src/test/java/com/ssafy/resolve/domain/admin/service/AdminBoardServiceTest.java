package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminBoardDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.dto.AdminBoardNoticeResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.service.BoardService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** 관리자 공지 지정 · 작성, 게시글 상세 (F1319, F1322). 매퍼와 BoardService 는 모킹한다. */
class AdminBoardServiceTest {

    private static final Long ADMIN_ID = 100L;

    private AdminBoardMapper mapper;
    private BoardService boardService;
    private AdminBoardService service;
    private AdminAuditService audit;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminBoardMapper.class);
        boardService = mock(BoardService.class);
        audit = mock(AdminAuditService.class);
        service = new AdminBoardService(mapper, boardService, audit);
    }

    private static void assertErrorCode(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 공지로_고정하면_바뀐_상태를_돌려준다() {
        when(mapper.updateBoardNotice(5L, true)).thenReturn(1);

        AdminBoardNoticeResponse response = service.setBoardNotice(ADMIN_ID, 5L, true);

        assertThat(response.boardId()).isEqualTo(5L);
        assertThat(response.notice()).isTrue();
    }

    @Test
    void 공지를_해제할_수_있다() {
        when(mapper.updateBoardNotice(5L, false)).thenReturn(1);

        assertThat(service.setBoardNotice(ADMIN_ID, 5L, false).notice()).isFalse();
        verify(mapper).updateBoardNotice(5L, false);
    }

    @Test
    void 없는_글의_공지를_바꾸면_404() {
        when(mapper.updateBoardNotice(anyLong(), anyBoolean())).thenReturn(0);

        assertErrorCode(() -> service.setBoardNotice(ADMIN_ID, 999L, true), ErrorCode.BOARD_NOT_FOUND);
        verify(audit, never()).recordContent(any(), any(), any(), any(), any());
    }

    @Test
    void 숨김_해제_공지_변경은_활동_로그를_남긴다() {
        when(mapper.updateBoardHidden(5L, true)).thenReturn(1);
        when(mapper.updateCommentHidden(7L, false)).thenReturn(1);
        when(mapper.updateBoardNotice(5L, false)).thenReturn(1);

        service.setBoardHidden(ADMIN_ID, 5L, true);
        service.setCommentHidden(ADMIN_ID, 7L, false);
        service.setBoardNotice(ADMIN_ID, 5L, false);

        verify(audit).recordContent(ADMIN_ID, AdminActionType.BOARD_HIDE, AdminTargetType.BOARD, 5L, null);
        verify(audit).recordContent(ADMIN_ID, AdminActionType.COMMENT_UNHIDE, AdminTargetType.COMMENT, 7L, null);
        verify(audit).recordContent(ADMIN_ID, AdminActionType.NOTICE_UNSET, AdminTargetType.BOARD, 5L, null);
    }

    @Test
    void 삭제는_작성자를_찾을_수_있게_지우기_전에_로그를_남긴다() {
        when(mapper.deleteBoard(5L)).thenReturn(1);
        when(mapper.deleteComment(7L)).thenReturn(1);

        service.deleteBoard(ADMIN_ID, 5L);
        service.deleteComment(ADMIN_ID, 7L);

        InOrder order = inOrder(audit, mapper);
        order.verify(audit).recordContent(ADMIN_ID, AdminActionType.BOARD_DELETE, AdminTargetType.BOARD, 5L, null);
        order.verify(mapper).deleteBoard(5L);
        order.verify(audit).recordContent(ADMIN_ID, AdminActionType.COMMENT_DELETE, AdminTargetType.COMMENT, 7L, null);
        order.verify(mapper).deleteComment(7L);
    }

    @Test
    void 없는_글_댓글을_지우면_404() {
        assertErrorCode(() -> service.deleteBoard(ADMIN_ID, 9L), ErrorCode.BOARD_NOT_FOUND);
        assertErrorCode(() -> service.deleteComment(ADMIN_ID, 9L), ErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    void 공지글_작성은_일반_글쓰기로_저장한_뒤_공지로_고정한다() {
        BoardRequest request = new BoardRequest(BoardType.FREE, null, "점검 안내", "본문");
        when(boardService.createBoardWithoutBannedWordCheck(ADMIN_ID, request)).thenReturn(42L);
        when(mapper.updateBoardNotice(42L, true)).thenReturn(1);

        Long boardId = service.createNotice(ADMIN_ID, request);

        assertThat(boardId).isEqualTo(42L);
        InOrder order = inOrder(boardService, mapper);
        order.verify(boardService).createBoardWithoutBannedWordCheck(ADMIN_ID, request);
        order.verify(mapper).updateBoardNotice(42L, true);
        verify(audit).recordContent(ADMIN_ID, AdminActionType.NOTICE_CREATE, AdminTargetType.BOARD, 42L, null);
    }

    @Test
    void 글_저장이_실패하면_공지로_고정하지_않는다() {
        BoardRequest request = new BoardRequest(BoardType.QUESTION, 999L, "제목", "본문");
        when(boardService.createBoardWithoutBannedWordCheck(ADMIN_ID, request))
                .thenThrow(new BusinessException(ErrorCode.PROBLEM_NOT_FOUND));

        assertErrorCode(() -> service.createNotice(ADMIN_ID, request), ErrorCode.PROBLEM_NOT_FOUND);
        verify(mapper, never()).updateBoardNotice(anyLong(), anyBoolean());
    }

    @Test
    void 관리자_상세는_없는_글이면_404() {
        when(mapper.findDetailById(1L)).thenReturn(null);

        assertErrorCode(() -> service.getBoard(1L), ErrorCode.BOARD_NOT_FOUND);
    }

    @Test
    void 관리자_상세는_숨긴_글도_돌려준다() {
        AdminBoardDetailResponse hidden = new AdminBoardDetailResponse(1L, "FREE", "제목", "본문", null, null, 0,
                true, false, null, null, java.util.List.of());
        when(mapper.findDetailById(1L)).thenReturn(hidden);

        assertThat(service.getBoard(1L).hidden()).isTrue();
    }
}
