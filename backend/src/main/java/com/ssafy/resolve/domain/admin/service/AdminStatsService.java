package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminDailyCount;
import com.ssafy.resolve.domain.admin.dto.AdminDailyStat;
import com.ssafy.resolve.domain.admin.dto.AdminMemberCounts;
import com.ssafy.resolve.domain.admin.dto.AdminStatsSummaryResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminAiStatsMapper;
import com.ssafy.resolve.domain.admin.mapper.AdminStatsMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F1321 관리자 대시보드 통계. 집계 값만 돌려준다. 날짜는 서버 Clock(Asia/Seoul) 기준이다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {

    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 90;

    private final AdminStatsMapper adminStatsMapper;
    private final AdminAiStatsMapper adminAiStatsMapper;
    private final Clock clock;

    /**
     * 요약 통계: 회원 수, 오늘 지표, 최근 days 일(오늘 포함) 일별 추이. 데이터가 없는 날도 0 으로 채운다.
     * @param days 1~90. 벗어나면 400 (INVALID_INPUT, field = "days")
     */
    public AdminStatsSummaryResponse getSummary(int days) {
        validateDays(days);
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.minusDays(days - 1L);
        LocalDateTime from = firstDay.atStartOfDay();
        LocalDateTime to = today.plusDays(1).atStartOfDay();

        Map<LocalDate, Long> newMembers = toMap(adminStatsMapper.countDailyNewMembers(from, to));
        Map<LocalDate, Long> solved = toMap(adminStatsMapper.countDailySolved(from, to));
        Map<LocalDate, Long> boards = toMap(adminStatsMapper.countDailyBoards(from, to));
        Map<LocalDate, Long> aiCalls = toMap(adminStatsMapper.countDailyAiCalls(from, to));

        List<AdminDailyStat> daily = new ArrayList<>(days);
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            daily.add(new AdminDailyStat(date,
                    newMembers.getOrDefault(date, 0L),
                    solved.getOrDefault(date, 0L),
                    boards.getOrDefault(date, 0L),
                    aiCalls.getOrDefault(date, 0L)));
        }
        AdminDailyStat todayStat = daily.get(daily.size() - 1);
        AdminMemberCounts members = adminStatsMapper.countMembers();

        return new AdminStatsSummaryResponse(
                members.total(), members.active(), members.suspended(),
                todayStat.newMembers(), todayStat.solvedCount(), todayStat.aiCalls(),
                adminStatsMapper.countHiddenBoards(), adminStatsMapper.countHiddenComments(),
                adminStatsMapper.countPendingReportTargets(), adminStatsMapper.countPendingProblemReports(),
                adminAiStatsMapper.countFailuresBetween(today.atStartOfDay(), to),
                daily);
    }

    /** 조회 기간(days) 1~90 확인. 벗어나면 400 (INVALID_INPUT, field = "days") */
    static void validateDays(int days) {
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "조회 기간(days)은 " + MIN_DAYS + "~" + MAX_DAYS + "일 사이로 입력해 주세요.", "days");
        }
    }

    private static Map<LocalDate, Long> toMap(List<AdminDailyCount> rows) {
        return rows.stream().collect(Collectors.toMap(AdminDailyCount::date, AdminDailyCount::count, Long::sum));
    }
}
