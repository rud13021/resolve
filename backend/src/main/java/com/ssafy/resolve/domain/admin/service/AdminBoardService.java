package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.dto.AdminBoardDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardNoticeResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminCommentHiddenResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.service.BoardService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * F1319 관리자 커뮤니티 관리: 게시글 목록 · 상세(숨김 포함), 게시글 · 댓글 숨김 / 강제 삭제, 공지 지정 · 작성.
 * 작성자와 관계없이 처리한다. 변경할 때마다 활동 로그(F1330)를 같은 트랜잭션으로 남긴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBoardService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminBoardMapper adminBoardMapper;
    private final BoardService boardService;
    private final AdminAuditService adminAuditService;

    public PageResponse<AdminBoardSummaryResponse> getBoards(BoardType boardType, Boolean hidden, Long memberId,
                                                             String keyword, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminBoardSearchCondition condition = new AdminBoardSearchCondition(
                boardType != null ? boardType.name() : null,
                hidden,
                memberId,
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                safeSize,
                (long) safePage * safeSize);

        List<AdminBoardSummaryResponse> boards = adminBoardMapper.findAll(condition);
        long total = adminBoardMapper.countAll(condition);
        return PageResponse.of(boards, safePage, safeSize, total);
    }

    /** F1322 관리자 게시글 상세. 숨긴 글 · 숨긴 댓글도 원래 내용으로 보여 주고 조회수는 올리지 않는다. 없는 글이면 404 */
    public AdminBoardDetailResponse getBoard(Long boardId) {
        AdminBoardDetailResponse board = adminBoardMapper.findDetailById(boardId);
        if (board == null) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        return board;
    }

    @Transactional
    public AdminBoardHiddenResponse setBoardHidden(Long adminId, Long boardId, boolean hidden) {
        if (adminBoardMapper.updateBoardHidden(boardId, hidden) == 0) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        adminAuditService.recordContent(adminId, hidden ? AdminActionType.BOARD_HIDE : AdminActionType.BOARD_UNHIDE,
                AdminTargetType.BOARD, boardId, null);
        return new AdminBoardHiddenResponse(boardId, hidden);
    }

    /** 공지 고정 / 해제. 숨긴 글도 바꿀 수 있다(숨긴 동안은 일반 목록에 나오지 않음). 없는 글이면 404 */
    @Transactional
    public AdminBoardNoticeResponse setBoardNotice(Long adminId, Long boardId, boolean notice) {
        if (adminBoardMapper.updateBoardNotice(boardId, notice) == 0) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        adminAuditService.recordContent(adminId, notice ? AdminActionType.NOTICE_SET : AdminActionType.NOTICE_UNSET,
                AdminTargetType.BOARD, boardId, null);
        return new AdminBoardNoticeResponse(boardId, notice);
    }

    /**
     * 공지글 작성: 일반 글쓰기(BoardService.createBoard)와 같은 검증 · 이미지 연결을 거친 뒤 공지로 고정한다.
     * 작성자는 관리자 본인이다. 한 트랜잭션이라 공지 고정에 실패하면 글도 저장되지 않는다.
     * @return 생성된 게시글 ID
     */
    @Transactional
    public Long createNotice(Long adminId, BoardRequest request) {
        // 공지는 금칙어를 검사하지 않는다 (F1335)
        Long boardId = boardService.createBoardWithoutBannedWordCheck(adminId, request);
        adminBoardMapper.updateBoardNotice(boardId, true);
        adminAuditService.recordContent(adminId, AdminActionType.NOTICE_CREATE, AdminTargetType.BOARD, boardId, null);
        return boardId;
    }

    /** 게시글 강제 삭제 (댓글은 FK CASCADE 로 함께 삭제, 복구 불가) */
    @Transactional
    public void deleteBoard(Long adminId, Long boardId) {
        // 지우기 전에 작성자 · 제목을 남긴다. (없는 글이면 아래에서 404 로 되돌려진다)
        adminAuditService.recordContent(adminId, AdminActionType.BOARD_DELETE, AdminTargetType.BOARD, boardId, null);
        if (adminBoardMapper.deleteBoard(boardId) == 0) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
    }

    @Transactional
    public AdminCommentHiddenResponse setCommentHidden(Long adminId, Long commentId, boolean hidden) {
        if (adminBoardMapper.updateCommentHidden(commentId, hidden) == 0) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
        adminAuditService.recordContent(adminId,
                hidden ? AdminActionType.COMMENT_HIDE : AdminActionType.COMMENT_UNHIDE,
                AdminTargetType.COMMENT, commentId, null);
        return new AdminCommentHiddenResponse(commentId, hidden);
    }

    /** 댓글 강제 삭제 (복구 불가) */
    @Transactional
    public void deleteComment(Long adminId, Long commentId) {
        adminAuditService.recordContent(adminId, AdminActionType.COMMENT_DELETE, AdminTargetType.COMMENT, commentId,
                null);
        if (adminBoardMapper.deleteComment(commentId) == 0) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
    }
}
