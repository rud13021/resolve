package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;

/** 챌린지 단계. 저장하지 않고 오늘(KST)과 기간으로 계산한다. 응답 status 는 명세 쿼리 값과 같은 소문자다. */
public enum ChallengePhase {
    UPCOMING("upcoming"),
    ONGOING("ongoing"),
    ENDED("ended");

    private final String apiValue;

    ChallengePhase(String apiValue) {
        this.apiValue = apiValue;
    }

    public String apiValue() {
        return apiValue;
    }

    public static ChallengePhase from(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (today.isBefore(startDate)) {
            return UPCOMING;
        }
        if (today.isAfter(endDate)) {
            return ENDED;
        }
        return ONGOING;
    }

    /** ongoing / upcoming / ended (대소문자 무시). 그 밖의 값이면 null */
    public static ChallengePhase parse(String value) {
        if (value == null) {
            return null;
        }
        for (ChallengePhase phase : values()) {
            if (phase.apiValue.equalsIgnoreCase(value.trim())) {
                return phase;
            }
        }
        return null;
    }
}
