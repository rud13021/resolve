package com.ssafy.resolve.domain.challenge.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** 챌린지 enum · 계산 규칙 (설계 §2, R1) */
class ChallengeDtoTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 10);
    private static final LocalDate END = LocalDate.of(2026, 12, 20);

    @Test
    void 단계는_오늘과_기간으로_계산한다() {
        assertThat(ChallengePhase.from(START, END, START.minusDays(1))).isEqualTo(ChallengePhase.UPCOMING);
        assertThat(ChallengePhase.from(START, END, START)).isEqualTo(ChallengePhase.ONGOING);
        assertThat(ChallengePhase.from(START, END, END)).isEqualTo(ChallengePhase.ONGOING);
        assertThat(ChallengePhase.from(START, END, END.plusDays(1))).isEqualTo(ChallengePhase.ENDED);
        assertThat(ChallengePhase.parse("Ongoing")).isEqualTo(ChallengePhase.ONGOING);
        assertThat(ChallengePhase.parse("done")).isNull();
    }

    @Test
    void 표시_상태는_끝난_챌린지의_IN_PROGRESS_만_FAILED_다() {
        assertThat(DisplayStatus.of("IN_PROGRESS", ChallengePhase.ONGOING)).isEqualTo(DisplayStatus.IN_PROGRESS);
        assertThat(DisplayStatus.of("IN_PROGRESS", ChallengePhase.UPCOMING)).isEqualTo(DisplayStatus.IN_PROGRESS);
        assertThat(DisplayStatus.of("IN_PROGRESS", ChallengePhase.ENDED)).isEqualTo(DisplayStatus.FAILED);
        assertThat(DisplayStatus.of("COMPLETED", ChallengePhase.ENDED)).isEqualTo(DisplayStatus.COMPLETED);
        assertThat(DisplayStatus.of("DROPPED", ChallengePhase.ENDED)).isEqualTo(DisplayStatus.DROPPED);
    }

    // T-P17
    @Test
    void 달성률은_ROUND_LEAST_count_target_x100_div_target_2() {
        assertThat(ChallengeParticipant.progressRate(8, 21)).isEqualByComparingTo(new BigDecimal("38.10"));
        assertThat(ChallengeParticipant.progressRate(1, 3)).isEqualByComparingTo(new BigDecimal("33.33"));
        assertThat(ChallengeParticipant.progressRate(2, 3)).isEqualByComparingTo(new BigDecimal("66.67"));
        assertThat(ChallengeParticipant.progressRate(30, 21)).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(ChallengeParticipant.progressRate(0, 5).scale()).isEqualTo(2);
    }

    @Test
    void 목표_유형과_원장_단위_키() {
        assertThat(GoalType.parseOrDefault(null)).isEqualTo(GoalType.SOLVE_COUNT);
        assertThat(GoalType.parseOrDefault(" ")).isEqualTo(GoalType.SOLVE_COUNT);
        assertThat(GoalType.parseOrDefault("STUDY_DAYS")).isEqualTo(GoalType.STUDY_DAYS);
        assertThat(GoalType.parseOrDefault("오답격파")).isNull();
        assertThat(GoalType.problemUnit(42L)).isEqualTo("P:42");
        assertThat(GoalType.dayUnit(LocalDate.of(2026, 12, 1))).isEqualTo("D:2026-12-01");
        assertThat(GoalType.wrongNoteUnit(7L)).isEqualTo("W:7");
        // 가장 긴 단위도 unit_key VARCHAR(40) 안에 들어간다
        assertThat(GoalType.problemUnit(Long.MIN_VALUE).length()).isLessThanOrEqualTo(40);
    }

    @Test
    void 전체_영역은_필터_없음으로_본다() {
        assertThat(Challenge.builder().category("전체").build().categoryFilter()).isNull();
        assertThat(Challenge.builder().category("").build().categoryFilter()).isNull();
        assertThat(Challenge.builder().category("기하").build().categoryFilter()).isEqualTo("기하");
    }
}
