package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 게시글 좋아요 (board_like). 한 회원은 한 글에 한 번만 좋아요할 수 있다. (uk_board_like) */
@Mapper
public interface BoardLikeMapper {

    boolean exists(@Param("boardId") Long boardId, @Param("memberId") Long memberId);

    /** 이미 있으면 DuplicateKeyException (uk_board_like) */
    int insert(@Param("boardId") Long boardId, @Param("memberId") Long memberId);

    /** 지운 행 수 (좋아요하지 않았으면 0) */
    int delete(@Param("boardId") Long boardId, @Param("memberId") Long memberId);

    /** 게시글의 좋아요 수 (탈퇴 회원 제외). 목록 · 상세의 likeCount 와 같은 식이다. */
    int countByBoardId(@Param("boardId") Long boardId);

    /** 내가 좋아요한 글 (좋아요한 최근순, 관리자가 숨긴 글 제외) */
    List<BoardSummaryResponse> findLikedBoards(@Param("memberId") Long memberId,
                                               @Param("size") int size, @Param("offset") long offset);

    long countLikedBoards(@Param("memberId") Long memberId);
}
