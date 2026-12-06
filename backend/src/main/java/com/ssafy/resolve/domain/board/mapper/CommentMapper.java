package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CommentMapper {

    List<CommentResponse> findByBoardId(Long boardId);

    CommentResponse findResponseById(Long commentId);

    Comment findById(Long commentId);

    int insert(Comment comment);

    int update(Comment comment);

    int delete(Long commentId);
}
