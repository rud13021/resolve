package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 관리자 요약 통계 (F1321). 매퍼는 모킹하고 오늘을 2026-12-10 (Asia/Seoul) 로 고정한다. */
class AdminStatsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    // 자정 직후: UTC 로는 전날이라, Clock 의 시간대로 오늘을 잡는지 확인된다.
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 0, 30);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private AdminStatsMapper mapper;
    private AdminStatsService service;
    private AdminAiStatsMapper aiMapper;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminStatsMapper.class);
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        aiMapper = mock(AdminAiStatsMapper.class);
        service = new AdminStatsService(mapper, aiMapper, clock);
        when(mapper.countMembers()).thenReturn(new AdminMemberCounts(10, 7, 2));
        when(mapper.countHiddenBoards()).thenReturn(3L);
        when(mapper.countHiddenComments()).thenReturn(4L);
        when(mapper.countPendingReportTargets()).thenReturn(6L);
        when(mapper.countPendingProblemReports()).thenReturn(2L);
        when(mapper.countDailyNewMembers(any(), any())).thenReturn(List.of());
        when(mapper.countDailySolved(any(), any())).thenReturn(List.of());
        when(mapper.countDailyBoards(any(), any())).thenReturn(List.of());
        when(mapper.countDailyAiCalls(any(), any())).thenReturn(List.of());
    }

    @Test
    void 데이터가_없는_날도_0으로_채워_오늘까지_연속된_날짜를_돌려준다() {
        when(mapper.countDailyNewMembers(any(), any())).thenReturn(List.of(
                new AdminDailyCount(TODAY.minusDays(5), 2), new AdminDailyCount(TODAY, 1)));
        when(mapper.countDailySolved(any(), any())).thenReturn(List.of(new AdminDailyCount(TODAY.minusDays(1), 9)));

        AdminStatsSummaryResponse summary = service.getSummary(7);

        List<AdminDailyStat> daily = summary.daily();
        assertThat(daily).hasSize(7);
        assertThat(daily).extracting(AdminDailyStat::date)
                .containsExactly(TODAY.minusDays(6), TODAY.minusDays(5), TODAY.minusDays(4), TODAY.minusDays(3),
                        TODAY.minusDays(2), TODAY.minusDays(1), TODAY);
        assertThat(daily).extracting(AdminDailyStat::newMembers).containsExactly(0L, 2L, 0L, 0L, 0L, 0L, 1L);
        assertThat(daily).extracting(AdminDailyStat::solvedCount).containsExactly(0L, 0L, 0L, 0L, 0L, 9L, 0L);
        assertThat(daily).extracting(AdminDailyStat::boardCount).containsOnly(0L);
    }

    @Test
    void 오늘_지표는_일별_추이의_마지막_날_값이고_회원_수와_숨김_신고_건수를_함께_준다() {
        when(mapper.countDailyNewMembers(any(), any())).thenReturn(List.of(new AdminDailyCount(TODAY, 3)));
        when(mapper.countDailySolved(any(), any())).thenReturn(List.of(new AdminDailyCount(TODAY, 12)));
        when(mapper.countDailyAiCalls(any(), any())).thenReturn(List.of(new AdminDailyCount(TODAY, 5)));
        when(aiMapper.countFailuresBetween(TODAY.atStartOfDay(), TODAY.plusDays(1).atStartOfDay())).thenReturn(4L);

        AdminStatsSummaryResponse summary = service.getSummary(1);

        assertThat(summary.daily()).hasSize(1);
        assertThat(summary.totalMembers()).isEqualTo(10);
        assertThat(summary.activeMembers()).isEqualTo(7);
        assertThat(summary.suspendedMembers()).isEqualTo(2);
        assertThat(summary.todayNewMembers()).isEqualTo(3);
        assertThat(summary.todaySolvedCount()).isEqualTo(12);
        assertThat(summary.todayAiCalls()).isEqualTo(5);
        assertThat(summary.hiddenBoards()).isEqualTo(3);
        assertThat(summary.hiddenComments()).isEqualTo(4);
        assertThat(summary.pendingReports()).isEqualTo(6);
        assertThat(summary.pendingProblemReports()).isEqualTo(2);
        assertThat(summary.todayAiFailures()).isEqualTo(4);
    }

    @Test
    void 조회_구간은_첫날_0시부터_내일_0시_전까지다() {
        service.getSummary(30);

        LocalDateTime from = TODAY.minusDays(29).atStartOfDay();
        LocalDateTime to = TODAY.plusDays(1).atStartOfDay();
        verify(mapper).countDailyNewMembers(from, to);
        verify(mapper).countDailySolved(from, to);
        verify(mapper).countDailyBoards(from, to);
        verify(mapper).countDailyAiCalls(from, to);
    }

    @Test
    void 최대_90일까지_조회할_수_있다() {
        assertThat(service.getSummary(90).daily()).hasSize(90);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 91, 365})
    void 기간이_1에서_90일을_벗어나면_400이고_DB를_조회하지_않는다(int days) {
        mapper = mock(AdminStatsMapper.class);
        service = new AdminStatsService(mapper, aiMapper, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));

        assertThatThrownBy(() -> service.getSummary(days))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(be.getField()).isEqualTo("days");
                });
        verifyNoInteractions(mapper);
    }
}
