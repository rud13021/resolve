package com.ssafy.resolve.domain.challenge.service.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 연속 계산 (설계 §14-4) */
class ChallengeStreakTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 14);

    private static List<LocalDate> days(int... offsets) {
        return Arrays.stream(offsets).mapToObj(D::plusDays).toList();
    }

    // T-K1: 3일 연속 → 하루 빠짐 → 2일: 최장 3, 현재 2
    @Test
    void 끊겨도_최장은_남고_현재는_다시_센다() {
        List<LocalDate> dates = days(-5, -4, -3, -1, 0);
        assertThat(ChallengeStreak.longest(dates)).isEqualTo(3);
        assertThat(ChallengeStreak.current(dates, D)).isEqualTo(2);
    }

    // T-K2: 오늘 아직 안 함, 어제까지 연속 → 현재 = 어제까지
    @Test
    void 오늘_아직_안_했으면_어제까지로_센다() {
        assertThat(ChallengeStreak.current(days(-3, -2, -1), D)).isEqualTo(3);
        assertThat(ChallengeStreak.current(days(-3, -2), D)).isZero();
    }

    // T-K5: 하루가 통째로 비면 (취소 기간 등) 끊긴다
    @Test
    void 빈_날이_있으면_끊긴다() {
        assertThat(ChallengeStreak.longest(days(0, 2, 4))).isEqualTo(1);
        assertThat(ChallengeStreak.longest(List.of())).isZero();
    }

    @Test
    void 중복_순서_null_은_무시한다() {
        List<LocalDate> dates = Arrays.asList(D, null, D.minusDays(1), D, D.minusDays(2));
        assertThat(ChallengeStreak.longest(dates)).isEqualTo(3);
        assertThat(ChallengeStreak.current(dates, D)).isEqualTo(3);
    }
}
