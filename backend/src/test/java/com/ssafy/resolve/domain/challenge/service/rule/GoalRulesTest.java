package com.ssafy.resolve.domain.challenge.service.rule;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.service.FakeProgressMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** 설계 §14-5 GoalRule 구조 정리가 기존 동작을 바꾸지 않았는지 (T-R1) */
class GoalRulesTest {

    private final GoalRules rules = GoalRules.defaults(new FakeProgressMapper());
    private final LocalDate today = LocalDate.of(2026, 12, 14);

    // T-R1: 모든 유형에 규칙이 있다
    @Test
    void 모든_유형에_규칙이_있다() {
        for (GoalType type : GoalType.values()) {
            assertThat(rules.of(type).type()).isEqualTo(type);
        }
    }

    // T-R1: 정답 제출 → SOLVE · CORRECT · STUDY_DAYS (리팩터링 전 SUBMIT_TYPES_CORRECT) + STREAK_SOLVE (§14-4)
    @Test
    void 정답_제출을_듣는_유형() {
        ProgressEvent event = ProgressEvent.problemSubmitted(1L, 10L, 100L, "기하", true, today);
        assertThat(rules.typesListeningTo(event))
                .containsExactlyInAnyOrder("SOLVE_COUNT", "CORRECT_COUNT", "STUDY_DAYS", "STREAK_SOLVE");
    }

    // T-R1: 오답 제출 → SOLVE · STUDY_DAYS (SUBMIT_TYPES_WRONG) + STREAK_SOLVE
    @Test
    void 오답_제출을_듣는_유형() {
        ProgressEvent event = ProgressEvent.problemSubmitted(1L, 10L, 100L, "기하", false, today);
        assertThat(rules.typesListeningTo(event))
                .containsExactlyInAnyOrder("SOLVE_COUNT", "STUDY_DAYS", "STREAK_SOLVE");
    }

    // T-R1: 오답 극복 → WRONG_RESOLVE (RESOLVE_TYPES)
    @Test
    void 오답_극복을_듣는_유형() {
        ProgressEvent event = ProgressEvent.wrongNoteResolved(1L, 10L, "기하", today);
        assertThat(rules.typesListeningTo(event)).containsExactly("WRONG_RESOLVE");
    }

    // T-R1: 목표 상한 · 하루 기준 메타데이터
    @Test
    void 목표_상한과_하루_기준() {
        assertThat(GoalType.SOLVE_COUNT.maxTarget(14)).isEqualTo(500);
        assertThat(GoalType.WRONG_RESOLVE.maxTarget(14)).isEqualTo(200);
        assertThat(GoalType.STUDY_DAYS.maxTarget(14)).isEqualTo(14);
        assertThat(GoalType.STUDY_DAYS.usesDailyMin()).isTrue();
        assertThat(GoalType.CORRECT_COUNT.usesDailyMin()).isFalse();
        assertThat(GoalType.STREAK_SOLVE.maxTarget(30)).isEqualTo(30);
        assertThat(GoalType.STREAK_SOLVE.usesDailyMin()).isTrue();
        assertThat(GoalType.STREAK_SOLVE.isStreak()).isTrue();
        assertThat(GoalType.STUDY_DAYS.isStreak()).isFalse();
    }
}
