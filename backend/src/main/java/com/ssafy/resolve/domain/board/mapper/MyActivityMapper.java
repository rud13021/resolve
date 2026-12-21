package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.MyBoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.MyCommentRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 마이페이지 내 활동 (내가 쓴 글 · 댓글, 활동 수). 관리자가 숨긴 글 · 댓글도 본인에게는 보여 준다. */
@Mapper
public interface MyActivityMapper {

    /** 내가 쓴 글 (최신순, 숨긴 글 포함). boardType 이 null 이면 모든 게시판 */
    List<MyBoardSummaryResponse> findMyBoards(@Param("memberId") Long memberId,
                                              @Param("boardType") String boardType,
                                              @Param("size") int size, @Param("offset") long offset);

    long countMyBoards(@Param("memberId") Long memberId, @Param("boardType") String boardType);

    /** 내가 쓴 댓글 (최신순, 숨긴 댓글 · 숨긴 글의 댓글 포함, 원문 그대로) */
    List<MyCommentRow> findMyComments(@Param("memberId") Long memberId,
                                      @Param("size") int size, @Param("offset") long offset);

    long countMyComments(@Param("memberId") Long memberId);

    /** 내 글 전체가 받은 좋아요 수 (탈퇴 회원 제외) */
    long sumReceivedLikes(@Param("memberId") Long memberId);
}
