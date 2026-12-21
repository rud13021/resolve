package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminAiDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminAiDailyStat;
import com.ssafy.resolve.domain.admin.dto.AdminAiFailureResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAiProviderStat;
import com.ssafy.resolve.domain.admin.dto.AdminAiStatsResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAiTypeStat;
import com.ssafy.resolve.domain.admin.mapper.AdminAiStatsMapper;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.global.common.PageResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F1328 · F1329 AI 모니터링: ai_call_log 집계(유형별 호출 수 · 실패율 · 응답 시간, 모델 비율, 일별 추이)와 실패 목록.
 * 회원 정보 · 요청 내용은 돌려주지 않는다. 날짜는 서버 Clock(Asia/Seoul) 기준이다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAiStatsService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminAiStatsMapper adminAiStatsMapper;
    private final Clock clock;

    /** 최근 days 일(오늘 포함, 1~90) 통계. 벗어나면 400 (field = days) */
    public AdminAiStatsResponse getStats(int days) {
        AdminStatsService.validateDays(days);
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.minusDays(days - 1L);
        LocalDateTime from = firstDay.atStartOfDay();
        LocalDateTime to = today.plusDays(1).atStartOfDay();

        Map<String, AdminAiTypeStat> found = adminAiStatsMapper.aggregateByType(from, to).stream()
                .collect(Collectors.toMap(AdminAiTypeStat::callType, Function.identity()));
        List<AdminAiTypeStat> byType = Arrays.stream(AiCallType.values())
                .map(type -> found.getOrDefault(type.name(), empty(type.name())))
                .toList();
        AdminAiTypeStat overall = adminAiStatsMapper.aggregateOverall(from, to);
        if (overall == null) {
            overall = empty("ALL");
        }

        List<AdminAiProviderStat> models = adminAiStatsMapper.countByModel(from, to);
        long successes = models.stream().mapToLong(AdminAiProviderStat::calls).sum();
        List<AdminAiProviderStat> providers = models.stream()
                .map(m -> new AdminAiProviderStat(m.provider(), m.usedModel(), m.calls(),
                        successes == 0 ? 0 : Math.round(m.calls() * 1000.0 / successes) / 10.0))
                .toList();

        Map<LocalDate, AdminAiDailyRow> dailyRows = adminAiStatsMapper.countDaily(from, to).stream()
                .collect(Collectors.toMap(AdminAiDailyRow::date, Function.identity()));
        List<AdminAiDailyStat> daily = new ArrayList<>(days);
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            AdminAiDailyRow row = dailyRows.get(date);
            daily.add(new AdminAiDailyStat(date, row == null ? 0 : row.calls(), row == null ? 0 : row.failures()));
        }
        return new AdminAiStatsResponse(days, overall, byType, providers, daily);
    }

    /** 실패한 호출 목록 (최신순). callType 생략 시 전체 */
    public PageResponse<AdminAiFailureResponse> getFailures(AiCallType callType, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String type = callType == null ? null : callType.name();
        List<AdminAiFailureResponse> failures =
                adminAiStatsMapper.findFailures(type, safeSize, (long) safePage * safeSize);
        return PageResponse.of(failures, safePage, safeSize, adminAiStatsMapper.countFailures(type));
    }

    private static AdminAiTypeStat empty(String callType) {
        return new AdminAiTypeStat(callType, 0, 0, null, null, null);
    }
}
