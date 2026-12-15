package com.ssafy.resolve.domain.challenge.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * 챌린지의 날짜 기준은 모두 KST 다 (설계 §0-3). 주입받은 Clock 으로만 "오늘" · "지금"을 구한다.
 * (인자 없는 LocalDate.now() · SQL CURDATE() 를 쓰지 않는다)
 */
public final class ChallengeTime {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private ChallengeTime() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(KST));
    }

    /** DATETIME 컬럼에 맞춰 초 단위로 자른다. */
    public static LocalDateTime now(Clock clock) {
        return LocalDateTime.now(clock.withZone(KST)).truncatedTo(ChronoUnit.SECONDS);
    }
}
