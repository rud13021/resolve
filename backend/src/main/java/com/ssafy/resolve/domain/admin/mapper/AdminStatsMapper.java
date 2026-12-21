package com.ssafy.resolve.domain.admin.mapper;

import com.ssafy.resolve.domain.admin.dto.AdminDailyCount;
import com.ssafy.resolve.domain.admin.dto.AdminMemberCounts;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 관리자 통계 (F1321). 집계 값만 조회한다. (개별 풀이 · AI 코칭 원문 · 주간 리포트 본문은 조회하지 않는다)
 * 일별 쿼리는 [from, to) 구간을 날짜별로 묶고, 건수가 0 인 날은 돌려주지 않는다.
 */
@Mapper
public interface AdminStatsMapper {

    AdminMemberCounts countMembers();

    long countHiddenBoards();

    long countHiddenComments();

    /** 대기 중 신고가 있는 대상(글 · 댓글) 수 */
    long countPendingReportTargets();

    long countPendingProblemReports();

    List<AdminDailyCount> countDailyNewMembers(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminDailyCount> countDailySolved(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<AdminDailyCount> countDailyBoards(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 저장된 AI 결과 수 (ai_coaching_log + ai_weekly_report). 실패한 호출은 기록이 없어 세지 않는다. */
    List<AdminDailyCount> countDailyAiCalls(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
