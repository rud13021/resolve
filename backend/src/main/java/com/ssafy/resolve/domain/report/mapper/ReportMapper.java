package com.ssafy.resolve.domain.report.mapper;

import com.ssafy.resolve.domain.report.dto.ProblemReport;
import com.ssafy.resolve.domain.report.dto.Report;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 사용자 신고 저장 (F1323, F1325). 처리 · 조회는 관리자 매퍼(AdminReportMapper, AdminProblemMapper)가 한다. */
@Mapper
public interface ReportMapper {

    /** 같은 회원 · 같은 대상이면 UNIQUE(uk_report_reporter_target) 위반 */
    void insert(Report report);

    boolean existsByReporter(@Param("reporterId") Long reporterId, @Param("targetType") String targetType,
                             @Param("targetId") Long targetId);

    long countPending(@Param("targetType") String targetType, @Param("targetId") Long targetId);

    void insertProblemReport(ProblemReport report);

    boolean existsPendingProblemReport(@Param("reporterId") Long reporterId, @Param("problemId") Long problemId);
}
