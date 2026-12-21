package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminBoardDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminBoardSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 관리자 커뮤니티 관리 (F1319). 작성자와 관계없이 처리하므로 일반 BoardMapper / CommentMapper 쿼리와 분리해 둔다.
 * 변경 메서드는 바뀐(찾은) 행 수를 돌려준다. 0 이면 없는 글 · 댓글이다.
 */
@Mapper
public interface AdminBoardMapper {

    List<AdminBoardSummaryResponse> findAll(AdminBoardSearchCondition condition);

    long countAll(AdminBoardSearchCondition condition);

    /** 숨긴 글도 조회한다. 댓글은 숨긴 것도 원래 내용으로 담는다. 없는 글이면 null */
    AdminBoardDetailResponse findDetailById(Long boardId);

    int updateBoardHidden(@Param("boardId") Long boardId, @Param("hidden") boolean hidden);

    int updateBoardNotice(@Param("boardId") Long boardId, @Param("notice") boolean notice);

    /** 댓글은 FK CASCADE 로 함께 삭제된다. */
    int deleteBoard(Long boardId);

    int updateCommentHidden(@Param("commentId") Long commentId, @Param("hidden") boolean hidden);

    int deleteComment(Long commentId);
}
