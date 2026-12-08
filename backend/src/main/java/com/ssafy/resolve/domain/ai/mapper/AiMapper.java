package com.ssafy.resolve.domain.ai.mapper;

import com.ssafy.resolve.domain.ai.dto.AiCoachingLog;
import com.ssafy.resolve.domain.ai.dto.AiCoachingLogRow;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReport;
import com.ssafy.resolve.domain.ai.dto.AiWeeklyReportRow;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiMapper {

    int insertCoachingLog(AiCoachingLog log);

    List<AiCoachingLogRow> findCoachingLogs(
            @Param("memberId") Long memberId,
            @Param("problemId") Long problemId,
            @Param("coachingType") String coachingType,
            @Param("size") int size,
            @Param("offset") int offset);

    long countCoachingLogs(
            @Param("memberId") Long memberId,
            @Param("problemId") Long problemId,
            @Param("coachingType") String coachingType);

    AiCoachingLogRow findCoachingLogById(@Param("coachingId") Long coachingId);

    int upsertWeeklyReport(AiWeeklyReport report);

    AiWeeklyReportRow findWeeklyReportByMemberAndStartDate(
            @Param("memberId") Long memberId,
            @Param("weekStartDate") LocalDate weekStartDate);

    List<AiWeeklyReportRow> findWeeklyReportsByMember(@Param("memberId") Long memberId);

    AiWeeklyReportRow findWeeklyReportById(@Param("reportId") Long reportId);
}