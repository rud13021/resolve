package com.ssafy.resolve.domain.board.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.dto.CommentRequest;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * 관리자가 숨긴 글 · 댓글은 일반 API 의 우회로로 읽거나 고칠 수 없다. 작성자의 삭제는 허용한다. DB 없이 모킹한다.
 * 숨긴 글: 상세 · 수정 · 댓글 조회 · 댓글 작성 · 댓글 수정이 404(BOARD_NOT_FOUND)
 * 숨긴 댓글: 작성자 수정이 403(HIDDEN_COMMENT_LOCKED)
 */
class BoardHiddenAccessTest {

    private static final Long WRITER_ID = 1L;
    private static final Long BOARD_ID = 10L;
    private static final Long COMMENT_ID = 100L;

    private BoardMapper boardMapper;
    private CommentMapper commentMapper;
    private BoardService boardService;
    private CommentService commentService;

    @BeforeEach
    void setUp() {
        boardMapper = mock(BoardMapper.class);
        commentMapper = mock(CommentMapper.class);
        MemberService memberService = mock(MemberService.class);
        boardService = new BoardService(boardMapper, commentMapper, memberService, mock(FollowMapper.class),
                mock(CommunityImageService.class),
                mock(BannedWordService.class));
        commentService = new CommentService(commentMapper, boardService, memberService, mock(CommunityImageService.class),
                mock(BannedWordService.class));
    }

    private void board(boolean hidden) {
        when(boardMapper.findById(BOARD_ID)).thenReturn(Board.builder()
                .boardId(BOARD_ID).memberId(WRITER_ID).boardType("FREE").title("제목").content("본문")
                .hidden(hidden).build());
    }

    private void comment(boolean hidden) {
        when(commentMapper.findById(COMMENT_ID)).thenReturn(Comment.builder()
                .commentId(COMMENT_ID).boardId(BOARD_ID).memberId(WRITER_ID).content("댓글").hidden(hidden).build());
    }

    private static BoardRequest boardRequest() {
        return new BoardRequest(BoardType.FREE, null, "새 제목", "새 본문");
    }

    private static void assertBoardNotFound(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.BOARD_NOT_FOUND);
    }

    // ── 숨긴 글 ──

    @Test
    void 숨긴_글은_상세_조회가_404_이고_조회수를_올리지_않는다() {
        board(true);

        assertBoardNotFound(() -> boardService.getBoard(BOARD_ID, null));
        verify(boardMapper, never()).increaseViewCount(any());
    }

    @Test
    void 숨긴_글은_댓글_조회와_작성이_404_다() {
        board(true);

        assertBoardNotFound(() -> commentService.getComments(BOARD_ID, null));
        assertBoardNotFound(() -> commentService.createComment(2L, BOARD_ID, new CommentRequest("댓글")));
        verify(commentMapper, never()).findByBoardId(any(), any());
        verify(commentMapper, never()).insert(any());
    }

    @Test
    void 숨긴_글은_작성자도_수정할_수_없다() {
        board(true);

        assertBoardNotFound(() -> boardService.updateBoard(WRITER_ID, BOARD_ID, boardRequest()));
        verify(boardMapper, never()).update(any());
    }

    @Test
    void 숨긴_글도_작성자는_삭제할_수_있다() {
        board(true);

        boardService.deleteBoard(WRITER_ID, BOARD_ID);

        verify(boardMapper).delete(BOARD_ID);
    }

    @Test
    void 숨긴_글에_달린_댓글은_수정이_404_이고_삭제는_된다() {
        board(true);
        comment(false);

        assertBoardNotFound(() -> commentService.updateComment(WRITER_ID, COMMENT_ID, new CommentRequest("수정")));
        verify(commentMapper, never()).update(any());

        commentService.deleteComment(WRITER_ID, COMMENT_ID);
        verify(commentMapper).delete(COMMENT_ID);
    }

    // ── 숨긴 댓글 ──

    @Test
    void 숨긴_댓글은_작성자도_수정할_수_없다() {
        board(false);
        comment(true);

        assertThatThrownBy(() -> commentService.updateComment(WRITER_ID, COMMENT_ID, new CommentRequest("수정")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.HIDDEN_COMMENT_LOCKED);
        assertThat(ErrorCode.HIDDEN_COMMENT_LOCKED.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(commentMapper, never()).update(any());
    }

    @Test
    void 숨긴_댓글도_작성자는_삭제할_수_있다() {
        board(false);
        comment(true);

        commentService.deleteComment(WRITER_ID, COMMENT_ID);

        verify(commentMapper).delete(COMMENT_ID);
    }

    // ── 숨기지 않은 글 · 댓글은 지금과 같다 ──

    @Test
    void 공개된_글은_댓글_조회_작성과_글_수정이_된다() {
        board(false);
        when(commentMapper.findByBoardId(BOARD_ID, null)).thenReturn(List.of());

        assertThat(commentService.getComments(BOARD_ID, null)).isEmpty();
        commentService.createComment(2L, BOARD_ID, new CommentRequest("댓글"));
        boardService.updateBoard(WRITER_ID, BOARD_ID, boardRequest());

        verify(commentMapper).insert(any());
        verify(boardMapper).update(any());
    }

    @Test
    void 공개된_댓글은_작성자가_수정할_수_있다() {
        board(false);
        comment(false);
        CommentResponse updated = mock(CommentResponse.class);
        when(commentMapper.findResponseById(COMMENT_ID, WRITER_ID)).thenReturn(updated);

        assertThat(commentService.updateComment(WRITER_ID, COMMENT_ID, new CommentRequest("수정"))).isSameAs(updated);
        verify(commentMapper).update(any());
    }

    @Test
    void 남의_댓글은_지금처럼_수정_삭제가_403_이다() {
        board(false);
        comment(false);

        assertThatThrownBy(() -> commentService.updateComment(2L, COMMENT_ID, new CommentRequest("수정")))
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_COMMENT_WRITER);
        assertThatThrownBy(() -> commentService.deleteComment(2L, COMMENT_ID))
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_COMMENT_WRITER);
    }
}
