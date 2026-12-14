package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;

/**
 * 챌린지 목표 유형 (R1). 유형마다 "같은 것을 두 번 세지 않는 단위"가 다르며, 원장 challenge_progress_log.unit_key 로 저장한다.
 * - SOLVE_COUNT   : 대상 영역 문제 제출 (정답 · 오답 무관)   → 문제 단위   P:{problemId}
 * - CORRECT_COUNT : 대상 영역 문제 정답 제출                 → 문제 단위   P:{problemId}
 * - STUDY_DAYS    : 그날(KST) 서로 다른 문제 dailyMin 개 이상 → 날짜 단위   D:{yyyy-MM-dd}
 * - WRONG_RESOLVE : 오답노트 쌍둥이 극복 성공                → 오답 단위   W:{detailId}
 */
public enum GoalType {
    SOLVE_COUNT(500),
    CORRECT_COUNT(500),
    STUDY_DAYS(Integer.MAX_VALUE),
    WRONG_RESOLVE(200);

    /** 목표 수치 상한. STUDY_DAYS 는 기간 일수로 따로 제한한다. */
    private final int maxTarget;

    GoalType(int maxTarget) {
        this.maxTarget = maxTarget;
    }

    public int maxTarget() {
        return maxTarget;
    }

    /** 생략하면 SOLVE_COUNT. 4종 밖의 값이면 null */
    public static GoalType parseOrDefault(String value) {
        if (value == null || value.isBlank()) {
            return SOLVE_COUNT;
        }
        return parse(value);
    }

    /** 4종 밖의 값이면 null */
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
