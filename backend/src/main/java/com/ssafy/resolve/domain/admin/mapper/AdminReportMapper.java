package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminReportItem;
import com.ssafy.resolve.domain.admin.dto.AdminReportRow;
import com.ssafy.resolve.domain.admin.dto.AdminReportTarget;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 관리자 신고 처리 (F1324). 신고 저장은 ReportMapper 가 한다. */
@Mapper
public interface AdminReportMapper {

    /** 상태별 신고를 대상 단위로 묶은 목록. targetType 이 null 이면 글 · 댓글 모두 */
    List<AdminReportRow> findGroups(@Param("status") String status, @Param("targetType") String targetType,
                                    @Param("size") int size, @Param("offset") long offset);

    long countGroups(@Param("status") String status, @Param("targetType") String targetType);

    /** 대상의 현재 상태. 삭제된 대상이면 null */
    AdminReportTarget findTarget(@Param("targetType") String targetType, @Param("targetId") Long targetId);

    /** 대상에 들어온 신고 전체 (최신순) */
    List<AdminReportItem> findReports(@Param("targetType") String targetType, @Param("targetId") Long targetId);

    long countPending(@Param("targetType") String targetType, @Param("targetId") Long targetId);

    /** 대상의 대기 중 신고를 한꺼번에 처리 → 처리한 수 */
    int handlePending(@Param("targetType") String targetType, @Param("targetId") Long targetId,
                      @Param("status") String status, @Param("adminId") Long adminId,
                      @Param("handledAt") LocalDateTime handledAt);
}
