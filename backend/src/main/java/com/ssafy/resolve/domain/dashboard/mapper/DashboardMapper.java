package com.ssafy.resolve.domain.dashboard.mapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DashboardMapper {

    Map<String, Object> findSummaryStats(@Param("memberId") Long memberId);

    Map<String, Object> findVisionSummary(@Param("memberId") Long memberId);

    List<LocalDate> findRecentStudyDatesDesc(@Param("memberId") Long memberId);

    List<Map<String,Object>> findCategoryBalances(@Param("memberId") Long memberId);

    List<Map<String,Object>> findWeakConcepts(
            @Param("memberId") Long memberId,
            @Param("limit") int limit);

    List<Map<String,Object>> findDailyTrends(
            @Param("memberId") Long memberId,
            @Param("days") int days);
}