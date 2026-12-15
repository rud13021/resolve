package com.ssafy.resolve.domain.board.service;

import com.ssafy.resolve.domain.board.dto.BoardLikeResponse;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.mapper.BoardLikeMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F1314 게시글 좋아요.
 * - 한 회원은 한 글에 한 번만 좋아요할 수 있고, 내 글에도 누를 수 있다.
 * - 관리자가 숨긴 글 · 없는 글은 좋아요 · 취소 모두 404 (BOARD_NOT_FOUND).
 * - 정지 · 탈퇴 회원은 게시글 · 댓글 작성과 같이 거절한다. (getActiveMember)
 * - 응답의 likeCount 는 저장 후 다시 센 값(탈퇴 회원 제외)이다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardLikeService {

    /** 목록 한 페이지의 최대 크기 (게시글 목록과 같다) */
    static final int MAX_PAGE_SIZE = 100;

    private final BoardLikeMapper boardLikeMapper;
    private final BoardService boardService;
    private final MemberService memberService;

    /** 좋아요. 이미 눌렀으면 409 ALREADY_LIKED */
    @Transactional
    public BoardLikeResponse like(Long memberId, Long boardId) {
        memberService.getActiveMember(memberId);
        boardService.getVisibleBoardOrThrow(boardId);
        if (boardLikeMapper.exists(boardId, memberId)) {
            throw new BusinessException(ErrorCode.ALREADY_LIKED);
        }
        try {
            boardLikeMapper.insert(boardId, memberId);
        } catch (DuplicateKeyException e) {
            // 동시에 두 번 요청된 경우 (uk_board_like)
            throw new BusinessException(ErrorCode.ALREADY_LIKED);
        }
        return new BoardLikeResponse(true, boardLikeMapper.countByBoardId(boardId));
    }

    /** 좋아요 취소. 누르지 않았으면 404 LIKE_NOT_FOUND */
    @Transactional
    public BoardLikeResponse unlike(Long memberId, Long boardId) {
        memberService.getActiveMember(memberId);
        boardService.getVisibleBoardOrThrow(boardId);
        if (boardLikeMapper.delete(boardId, memberId) == 0) {
            throw new BusinessException(ErrorCode.LIKE_NOT_FOUND);
        }
        return new BoardLikeResponse(false, boardLikeMapper.countByBoardId(boardId));
    }

    /** 내가 좋아요한 글 (좋아요한 최근순, 숨긴 글 제외, 페이징) */
    public PageResponse<BoardSummaryResponse> getMyLikedBoards(Long memberId, int page, int size) {
        memberService.getActiveMember(memberId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        List<BoardSummaryResponse> boards =
                boardLikeMapper.findLikedBoards(memberId, safeSize, (long) safePage * safeSize);
        long total = boardLikeMapper.countLikedBoards(memberId);
        return PageResponse.of(boards, safePage, safeSize, total);
    }
}
