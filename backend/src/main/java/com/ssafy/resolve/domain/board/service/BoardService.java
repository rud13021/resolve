package com.ssafy.resolve.domain.board.service;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardDetailResponse;
import com.ssafy.resolve.domain.board.dto.BoardRequest;
import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
import com.ssafy.resolve.domain.board.dto.BoardSort;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.BoardWithWriter;
import com.ssafy.resolve.domain.board.dto.ProblemSummaryResponse;
import com.ssafy.resolve.domain.board.image.dto.ImageTarget;
import com.ssafy.resolve.domain.board.image.service.CommunityImageService;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.follow.mapper.FollowMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.moderation.service.BannedWordService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardService {

    private static final int MAX_PAGE_SIZE = 100;

    private final BoardMapper boardMapper;
    private final CommentMapper commentMapper;
    private final MemberService memberService;
    private final FollowMapper followMapper;
    private final CommunityImageService communityImageService;
    private final BannedWordService bannedWordService;

    /**
     * F1314 게시글 목록 (유형 · 문제 · 키워드 필터 + 페이징). following 이면 로그인한 회원이 팔로우하는 회원의 글만 보여 준다. (팔로잉 피드)
     * 정렬은 sort = latest(최신순, 기본) | likes(좋아요 많은 순, 같으면 최신순). 어느 쪽이든 공지가 맨 위에 온다.
     * @param sort 생략하면 latest. 목록에 없는 값이면 400 (INVALID_INPUT, field = "sort")
     * @param loginMemberId 로그인하지 않았으면 null. following 인데 null 이면 401
     */
    public PageResponse<BoardSummaryResponse> getBoards(BoardType boardType, Long problemId, String keyword,
                                                        boolean following, String sort, Long loginMemberId,
                                                        int page, int size) {
        BoardSort boardSort = BoardSort.from(sort);
        if (following && loginMemberId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        BoardSearchCondition condition = new BoardSearchCondition(
                boardType != null ? boardType.name() : null,
                problemId,
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                following ? loginMemberId : null,
                boardSort.value(),
                safeSize,
                (long) safePage * safeSize);

        List<BoardSummaryResponse> boards = boardMapper.findAll(condition);
        long total = boardMapper.countAll(condition);
        return PageResponse.of(boards, safePage, safeSize, total);
    }

    /**
     * F1314 게시글 상세 (조회수 +1, 태그된 문제 요약 · 댓글 포함)
     * 작성자 본인이 볼 때는 조회수를 올리지 않는다. (수정 화면 진입 · 수정 후 복귀 시 조회수가 오르지 않도록)
     * @param loginMemberId 로그인하지 않았으면 null
     */
    @Transactional
    public BoardDetailResponse getBoard(Long boardId, Long loginMemberId) {
        Board origin = getVisibleBoardOrThrow(boardId);
        if (!origin.getMemberId().equals(loginMemberId)) {
            boardMapper.increaseViewCount(boardId);
        }
        // 관리자가 숨긴 글은 상세에서 빠지므로 없는 글로 처리한다. (예외로 롤백되어 조회수도 오르지 않는다)
        BoardWithWriter board = boardMapper.findDetailById(boardId, loginMemberId);
        if (board == null) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        ProblemSummaryResponse problem = board.problemId() != null
                ? boardMapper.findProblemSummary(board.problemId())
                : null;

        return new BoardDetailResponse(
                board.boardId(), board.boardType(), board.title(), board.content(), board.writer(),
                isWriterFollowedBy(board, loginMemberId),
                board.viewCount(), board.likeCount(), board.likedByMe(), board.createdAt(), board.updatedAt(),
                problem, commentMapper.findByBoardId(boardId, loginMemberId));
    }

    /** 작성자 옆 팔로우 버튼용. 비로그인 · 내 글 · 탈퇴한 작성자는 팔로우 대상이 아니므로 false */
    private boolean isWriterFollowedBy(BoardWithWriter board, Long loginMemberId) {
        Long writerId = board.writer().memberId();
        if (loginMemberId == null || board.writer().withdrawn() || writerId.equals(loginMemberId)) {
            return false;
        }
        return followMapper.exists(loginMemberId, writerId);
    }

    /** F1314 게시글 작성 → 생성된 게시글 ID 반환. 본문에 쓴 이미지를 이 글에 붙인다. (남의 · 없는 이미지면 400, 글도 저장 안 됨) */
    @Transactional
    public Long createBoard(Long memberId, BoardRequest request) {
        memberService.getActiveMember(memberId);
        validateProblem(request.problemId());
        bannedWordService.check("title", request.title(), "content", request.content());
        return insertBoard(memberId, request);
    }

    /** 관리자 공지 작성용 (F1319): 금칙어를 검사하지 않는다. 그 밖의 검사 · 이미지 연결은 일반 작성과 같다. */
    @Transactional
    public Long createBoardWithoutBannedWordCheck(Long memberId, BoardRequest request) {
        memberService.getActiveMember(memberId);
        validateProblem(request.problemId());
        return insertBoard(memberId, request);
    }

    private Long insertBoard(Long memberId, BoardRequest request) {
        Board board = Board.builder()
                .memberId(memberId)
                .problemId(request.problemId())
                .boardType(request.boardType().name())
                .title(request.title().trim())
                .content(request.content())
                .build();
        boardMapper.insert(board);
        communityImageService.syncImages(memberId, ImageTarget.board(board.getBoardId()), board.getContent());
        return board.getBoardId();
    }

    /** F1314 게시글 수정 (작성자 본인). 관리자가 숨긴 글은 없는 글로 처리한다(404). 본문에서 빠진 이미지는 떼어 낸다. */
    @Transactional
    public void updateBoard(Long memberId, Long boardId, BoardRequest request) {
        memberService.getActiveMember(memberId);
        Board board = getWritableBoard(memberId, getVisibleBoardOrThrow(boardId));
        validateProblem(request.problemId());
        bannedWordService.check("title", request.title(), "content", request.content());

        board.setProblemId(request.problemId());
        board.setBoardType(request.boardType().name());
        board.setTitle(request.title().trim());
        board.setContent(request.content());
        boardMapper.update(board);
        communityImageService.syncImages(memberId, ImageTarget.board(boardId), board.getContent());
    }

    /**
     * F1314 게시글 삭제 (작성자 본인, 댓글은 FK CASCADE 로 함께 삭제). 관리자가 숨긴 글도 작성자는 지울 수 있다.
     * 글 · 댓글 이미지는 FK SET NULL 로 연결만 끊기고, 정리 작업이 파일과 함께 지운다.
     */
    @Transactional
    public void deleteBoard(Long memberId, Long boardId) {
        memberService.getActiveMember(memberId);
        getWritableBoard(memberId, getBoardOrThrow(boardId));
        boardMapper.delete(boardId);
    }

    /** 존재하는 게시글인지 확인. 관리자가 숨긴 글도 돌려준다. (작성자 삭제처럼 숨긴 글도 허용하는 곳에서만 쓴다) */
    public Board getBoardOrThrow(Long boardId) {
        Board board = boardMapper.findById(boardId);
        if (board == null) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        return board;
    }

    /**
     * 공개된 게시글만 돌려준다. 관리자가 숨긴 글은 상세와 같이 없는 글(404 BOARD_NOT_FOUND)로 처리한다.
     * 일반 API 의 조회 · 수정 · 댓글 조회 · 댓글 작성 · 댓글 수정에서 쓴다. (관리자 API 는 별도 매퍼를 쓴다)
     */
    public Board getVisibleBoardOrThrow(Long boardId) {
        Board board = getBoardOrThrow(boardId);
        if (board.isHidden()) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        return board;
    }

    private Board getWritableBoard(Long memberId, Board board) {
        if (!board.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_BOARD_WRITER);
        }
        return board;
    }

    private void validateProblem(Long problemId) {
        if (problemId != null && !boardMapper.existsProblem(problemId)) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
    }
}
