package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.BoardSearchCondition;
import com.ssafy.resolve.domain.board.dto.BoardSummaryResponse;
import com.ssafy.resolve.domain.board.dto.BoardWithWriter;
import com.ssafy.resolve.domain.board.dto.ProblemSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BoardMapper {

    List<BoardSummaryResponse> findAll(BoardSearchCondition condition);

    long countAll(BoardSearchCondition condition);

    Board findById(Long boardId);

    /** 상세 조회용 (작성자 닉네임 포함) */
    BoardWithWriter findDetailById(Long boardId);

    ProblemSummaryResponse findProblemSummary(Long problemId);

    boolean existsProblem(Long problemId);

    int increaseViewCount(Long boardId);

    int insert(Board board);

    int update(Board board);

    int delete(Long boardId);
}
