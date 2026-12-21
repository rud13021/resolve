package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminAiDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminAiFailureResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAiProviderStat;
import com.ssafy.resolve.domain.admin.dto.AdminAiTypeStat;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** AI 모니터링 (ai_call_log, F1328 · F1329). 모든 기간은 [from, to) */
@Mapper
public interface AdminAiStatsMapper {

    /** 유형별 집계 (호출이 있는 유형만) */
    List<AdminAiTypeStat> aggregateByType(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 전체 합계 (callType = "ALL"). 호출이 없으면 calls = 0 */
    AdminAiTypeStat aggregateOverall(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 성공한 호출의 모델별 건수 (ratio 는 0, 서비스가 채운다) */
    List<AdminAiProviderStat> countByModel(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminAiDailyRow> countDaily(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 실패한 호출 (최신순) */
    List<AdminAiFailureResponse> findFailures(@Param("callType") String callType,
                                              @Param("size") int size, @Param("offset") long offset);

    long countFailures(@Param("callType") String callType);

    long countFailuresBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
