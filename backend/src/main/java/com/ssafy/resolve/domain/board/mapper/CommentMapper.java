package com.ssafy.resolve.domain.board.mapper;

import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.dto.CommentResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CommentMapper {

    /** 게시글의 댓글 목록. writerFollowedByMe 는 viewerId(로그인한 회원) 기준, 비로그인이면 null */
    List<CommentResponse> findByBoardId(@Param("boardId") Long boardId, @Param("viewerId") Long viewerId);

    CommentResponse findResponseById(@Param("commentId") Long commentId, @Param("viewerId") Long viewerId);

    Comment findById(Long commentId);

    int insert(Comment comment);

    int update(Comment comment);

    int delete(Long commentId);
}
