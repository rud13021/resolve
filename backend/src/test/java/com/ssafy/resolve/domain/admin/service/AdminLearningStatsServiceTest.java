package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.resolve.domain.admin.dto.AdminLearningStatsResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminLearningStatsMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AdminLearningStatsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    private AdminLearningStatsMapper mapper;
    private AdminLearningStatsService service;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminLearningStatsMapper.class);
        service = new AdminLearningStatsService(mapper, Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE));
    }

    @Test
    void 취약_개념은_10개까지_활성_회원은_오늘_포함_30일_기준으로_센다() {
        AdminLearningStatsResponse stats = service.getStats(20);

        assertThat(stats.minAttempts()).isEqualTo(20);
        assertThat(stats.activeDays()).isEqualTo(30);
        verify(mapper).findWeakConcepts(20, 10);
        verify(mapper).findLearnerGroups(TODAY.minusDays(29).atStartOfDay());
        verify(mapper).findCategoryAccuracy();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3, 1001})
    void 최소_풀이_수가_1에서_1000을_벗어나면_400(int minAttempts) {
        assertThatThrownBy(() -> service.getStats(minAttempts))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("minAttempts"));
        verifyNoInteractions(mapper);
    }
}
