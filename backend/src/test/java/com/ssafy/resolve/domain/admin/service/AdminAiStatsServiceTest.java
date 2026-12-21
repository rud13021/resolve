package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminAiDailyRow;
import com.ssafy.resolve.domain.admin.dto.AdminAiDailyStat;
import com.ssafy.resolve.domain.admin.dto.AdminAiProviderStat;
import com.ssafy.resolve.domain.admin.dto.AdminAiStatsResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAiTypeStat;
import com.ssafy.resolve.domain.admin.mapper.AdminAiStatsMapper;
import com.ssafy.resolve.domain.ai.dto.AiCallType;
import com.ssafy.resolve.global.exception.BusinessException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AdminAiStatsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    private AdminAiStatsMapper mapper;
    private AdminAiStatsService service;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminAiStatsMapper.class);
        Clock clock = Clock.fixed(TODAY.atTime(0, 30).atZone(ZONE).toInstant(), ZONE);
        service = new AdminAiStatsService(mapper, clock);
    }

    @Test
    void 유형은_호출이_없어도_셋_모두_돌려주고_날짜는_0으로_채운다() {
        when(mapper.aggregateByType(any(), any())).thenReturn(List.of(
                new AdminAiTypeStat("VISION_GRADING", 4, 1, 25.0, 3000L, 5000L)));
        when(mapper.aggregateOverall(any(), any())).thenReturn(new AdminAiTypeStat("ALL", 4, 1, 25.0, 3000L, 5000L));
        when(mapper.countDaily(any(), any())).thenReturn(List.of(new AdminAiDailyRow(TODAY.minusDays(1), 4, 1)));

        AdminAiStatsResponse stats = service.getStats(3);

        assertThat(stats.byType()).extracting(AdminAiTypeStat::callType)
                .containsExactly("RAG_TUTOR", "VISION_GRADING", "WEEKLY_REPORT");
        assertThat(stats.byType().get(0)).isEqualTo(new AdminAiTypeStat("RAG_TUTOR", 0, 0, null, null, null));
        assertThat(stats.byType().get(1).p95LatencyMs()).isEqualTo(5000L);
        assertThat(stats.daily()).containsExactly(
                new AdminAiDailyStat(TODAY.minusDays(2), 0, 0),
                new AdminAiDailyStat(TODAY.minusDays(1), 4, 1),
                new AdminAiDailyStat(TODAY, 0, 0));
        verify(mapper).aggregateByType(TODAY.minusDays(2).atStartOfDay(), TODAY.plusDays(1).atStartOfDay());
    }

    @Test
    void 모델_비율은_성공_호출_중_퍼센트다() {
        when(mapper.countByModel(any(), any())).thenReturn(List.of(
                new AdminAiProviderStat("gms", "gms/gpt-5.4-mini", 2, 0),
                new AdminAiProviderStat("gemini", "gemini/gemini-flash-latest", 1, 0)));

        List<AdminAiProviderStat> providers = service.getStats(7).providers();

        assertThat(providers).extracting(AdminAiProviderStat::ratio).containsExactly(66.7, 33.3);
    }

    @Test
    void 호출이_하나도_없으면_전체_합계도_0이다() {
        AdminAiStatsResponse stats = service.getStats(1);

        assertThat(stats.overall()).isEqualTo(new AdminAiTypeStat("ALL", 0, 0, null, null, null));
        assertThat(stats.providers()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 91})
    void 기간이_1에서_90일을_벗어나면_400(int days) {
        assertThatThrownBy(() -> service.getStats(days))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("days"));
        verifyNoInteractions(mapper);
    }

    @Test
    void 실패_목록은_유형으로_거르고_페이지_크기를_100으로_제한한다() {
        service.getFailures(AiCallType.RAG_TUTOR, 2, 1000);

        verify(mapper).findFailures("RAG_TUTOR", 100, 200L);
        verify(mapper).countFailures("RAG_TUTOR");
    }
}
