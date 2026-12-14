package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;

/**
 * 챌린지 목표 유형 (R1). 유형마다 "같은 것을 두 번 세지 않는 단위"가 다르며, 원장 challenge_progress_log.unit_key 로 저장한다.
 * - SOLVE_COUNT   : 대상 영역 문제 제출 (정답 · 오답 무관)   → 문제 단위   P:{problemId}
 * - CORRECT_COUNT : 대상 영역 문제 정답 제출                 → 문제 단위   P:{problemId}
 * - STUDY_DAYS    : 그날(KST) 서로 다른 문제 dailyMin 개 이상 → 날짜 단위   D:{yyyy-MM-dd}
 * - WRONG_RESOLVE : 오답노트 쌍둥이 극복 성공                → 오답 단위   W:{detailId}
 * - STREAK_SOLVE  : 그날(KST) 서로 다른 문제 dailyMin 개 이상 → 날짜 단위   D:{yyyy-MM-dd}, 진행 값은 최장 연속 일수 (§14-4)
 */
public enum GoalType {
    SOLVE_COUNT(500, false),
    CORRECT_COUNT(500, false),
    STUDY_DAYS(Integer.MAX_VALUE, true),
    WRONG_RESOLVE(200, false),
    STREAK_SOLVE(Integer.MAX_VALUE, true);

    /** 목표 수치 상한. 날짜 단위 유형(usesDailyMin)은 기간 일수로 따로 제한한다. */
    private final int maxTarget;
    /** 날짜 단위 유형: 하루 기준 dailyMin 을 쓰고, 목표 상한이 기간 일수다. */
    private final boolean dayBased;

    GoalType(int maxTarget, boolean dayBased) {
        this.maxTarget = maxTarget;
        this.dayBased = dayBased;
    }

    public int maxTarget() {
        return maxTarget;
    }

    /** 기간 일수까지 반영한 목표 상한 */
    public int maxTarget(long periodDays) {
        return dayBased ? (int) Math.min(periodDays, Integer.MAX_VALUE) : maxTarget;
    }

    /** 진행 값이 최장 연속 일수인 유형인가 */
    public boolean isStreak() {
        return this == STREAK_SOLVE;
    }

    /** 하루 기준(dailyMin)을 쓰는 유형인가 */
    public boolean usesDailyMin() {
        return dayBased;
    }

    /** 생략하면 SOLVE_COUNT. 정의된 유형 밖의 값이면 null */
    public static GoalType parseOrDefault(String value) {
        if (value == null || value.isBlank()) {
            return SOLVE_COUNT;
        }
        return parse(value);
    }

    /** 정의된 유형 밖의 값이면 null */
    public static GoalType parse(String value) {
        if (value == null) {
            return null;
        }
        for (GoalType type : values()) {
            if (type.name().equals(value.trim())) {
                return type;
            }
        }
        return null;
    }

    public static String problemUnit(Long problemId) {
        return "P:" + problemId;
    }

    public static String dayUnit(LocalDate date) {
        return "D:" + date;
    }

    public static String wrongNoteUnit(Long detailId) {
        return "W:" + detailId;
    }
}
