package com.ssafy.resolve.domain.study.mapper;

import com.ssafy.resolve.domain.study.dto.StudyDetailItemResponse;
import com.ssafy.resolve.domain.study.dto.StudyLog;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.StudyLogSummaryResponse;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StudyLogMapper {

    List<StudyLogSummaryResponse> findLogsByMember(
            @Param("memberId") Long memberId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    StudyLog findById(@Param("logId") Long logId);

    StudyLog findLatestByMemberAndDate(
            @Param("memberId") Long memberId,
            @Param("studyDate") LocalDate studyDate);

    List<StudyDetailItemResponse> findDetailsByLogId(@Param("logId") Long logId);

    int insertLog(StudyLog studyLog);

    int updateLog(StudyLog studyLog);

    int deleteLog(@Param("logId") Long logId);

    int insertDetail(StudyLogDetail detail);

    int incrementActiveChallengeProgress(
            @Param("memberId") Long memberId,
            @Param("category") String category);
}