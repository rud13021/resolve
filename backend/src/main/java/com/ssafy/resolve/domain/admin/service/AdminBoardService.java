package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminBoardHiddenResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminCommentHiddenResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** F1319 관리자 커뮤니티 관리: 게시글 목록(숨김 포함), 게시글 · 댓글 숨김 / 강제 삭제. 작성자와 관계없이 처리한다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminBoardService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminBoardMapper adminBoardMapper;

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

    @Transactional
    public AdminBoardHiddenResponse setBoardHidden(Long boardId, boolean hidden) {
        if (adminBoardMapper.updateBoardHidden(boardId, hidden) == 0) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        return new AdminBoardHiddenResponse(boardId, hidden);
    }

    /** 게시글 강제 삭제 (댓글은 FK CASCADE 로 함께 삭제, 복구 불가) */
    @Transactional
    public void deleteBoard(Long boardId) {
        if (adminBoardMapper.deleteBoard(boardId) == 0) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
    }

    @Transactional
    public AdminCommentHiddenResponse setCommentHidden(Long commentId, boolean hidden) {
        if (adminBoardMapper.updateCommentHidden(commentId, hidden) == 0) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
        return new AdminCommentHiddenResponse(commentId, hidden);
    }

    /** 댓글 강제 삭제 (복구 불가) */
    @Transactional
    public void deleteComment(Long commentId) {
        if (adminBoardMapper.deleteComment(commentId) == 0) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
    }
}
