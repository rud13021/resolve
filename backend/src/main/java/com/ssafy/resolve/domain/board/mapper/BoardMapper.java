package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.BoardWithWriter;
import com.ssafy.resolve.domain.board.dto.ProblemSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BoardMapper {

    List<BoardSummaryResponse> findAll(BoardSearchCondition condition);

    long countAll(BoardSearchCondition condition);

    Board findById(Long boardId);

    /**
     * 상세 조회용 (작성자 닉네임 · 좋아요 수 포함). likedByMe 도 같은 쿼리에서 EXISTS 로 계산한다.
     * @param loginMemberId 로그인하지 않았으면 null (likedByMe = false)
     */
    BoardWithWriter findDetailById(@Param("boardId") Long boardId, @Param("loginMemberId") Long loginMemberId);

    ProblemSummaryResponse findProblemSummary(Long problemId);

    boolean existsProblem(Long problemId);

    int increaseViewCount(Long boardId);

    int insert(Board board);

    int update(Board board);

    int delete(Long boardId);
}
