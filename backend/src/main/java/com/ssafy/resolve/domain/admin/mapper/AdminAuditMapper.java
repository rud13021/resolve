package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminActionLog;
import com.ssafy.resolve.domain.admin.dto.AdminActivityResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogRow;
import com.ssafy.resolve.domain.admin.dto.AdminAuditSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminContentOwner;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 관리자 활동 로그 (admin_action_log, F1330 · F1331) */
@Mapper
public interface AdminAuditMapper {

    int insert(AdminActionLog log);

    /** 최신순 */
    List<AdminAuditLogRow> findAll(AdminAuditSearchCondition condition);

    long countAll(AdminAuditSearchCondition condition);

    /**
     * 회원 제재 이력: 그 회원에 대한 정지 · 해제와, 그 회원이 쓴 글 · 댓글에 대한 숨김 · 삭제 · 신고 처리
     * (detail.writerId 로 찾는다). 최신순 limit 건
     */
    List<AdminAuditLogRow> findMemberHistory(@Param("memberId") Long memberId, @Param("limit") int limit);

    boolean existsMember(@Param("memberId") Long memberId);

    /** 최근 가입 + 관리자 활동을 시각 순으로 섞어 limit 건 */
    List<AdminActivityResponse> findRecentActivities(@Param("limit") int limit);

    /** 글 작성자 · 제목. 없는 글이면 null */
    AdminContentOwner findBoardOwner(@Param("boardId") Long boardId);

    /** 댓글 작성자 · 글 ID · 글 제목. 없는 댓글이면 null */
    AdminContentOwner findCommentOwner(@Param("commentId") Long commentId);
}
