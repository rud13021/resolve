package com.ssafy.resolve.domain.board.service;

import com.ssafy.resolve.domain.board.dto.BoardType;
import com.ssafy.resolve.domain.board.dto.MyActivitySummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyBoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyCommentResponse;
import com.ssafy.resolve.domain.board.mapper.BoardLikeMapper;
import com.ssafy.resolve.domain.board.mapper.MyActivityMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 마이페이지 내 활동: 내가 쓴 글 · 댓글, 활동 수.
 * - 관리자가 숨긴 글 · 댓글도 본인에게는 보여 준다. (내 글이 왜 사라졌는지 알 수 있게 hidden 으로 표시)
 * - 숨긴 댓글은 원문 대신 안내 문구, 원글이 숨겨진 댓글은 원글 제목 · 번호를 내려 주지 않는다. (MyCommentResponse.from)
 * - 활동 수의 글 · 댓글 수는 두 목록의 totalElements 와 같은 기준(숨긴 것 포함)으로 센다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyActivityService {

    /** 목록 한 페이지의 최대 크기 (게시글 목록과 같다) */
    static final int MAX_PAGE_SIZE = 100;

    private final MyActivityMapper myActivityMapper;
    private final BoardLikeMapper boardLikeMapper;
    private final MemberService memberService;

    /** 내가 쓴 글 (최신순, 숨긴 글 포함). boardType 이 null 이면 모든 게시판 */
    public PageResponse<MyBoardSummaryResponse> getMyBoards(Long memberId, BoardType boardType, int page, int size) {
        memberService.getActiveMember(memberId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String type = boardType != null ? boardType.name() : null;
        List<MyBoardSummaryResponse> boards =
                myActivityMapper.findMyBoards(memberId, type, safeSize, (long) safePage * safeSize);
        return PageResponse.of(boards, safePage, safeSize, myActivityMapper.countMyBoards(memberId, type));
    }

    /** 내가 쓴 댓글 (최신순, 숨긴 댓글 · 숨긴 글의 댓글 포함) */
    public PageResponse<MyCommentResponse> getMyComments(Long memberId, int page, int size) {
        memberService.getActiveMember(memberId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        List<MyCommentResponse> comments = myActivityMapper
                .findMyComments(memberId, safeSize, (long) safePage * safeSize)
                .stream()
                .map(MyCommentResponse::from)
                .toList();
        return PageResponse.of(comments, safePage, safeSize, myActivityMapper.countMyComments(memberId));
    }

    /** 활동 수 { boardCount, commentCount, receivedLikeCount, likedBoardCount } */
    public MyActivitySummaryResponse getSummary(Long memberId) {
        memberService.getActiveMember(memberId);
        return new MyActivitySummaryResponse(
                myActivityMapper.countMyBoards(memberId, null),
                myActivityMapper.countMyComments(memberId),
                myActivityMapper.sumReceivedLikes(memberId),
                boardLikeMapper.countLikedBoards(memberId));
    }
}
