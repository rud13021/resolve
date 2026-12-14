package com.ssafy.resolve.domain.challenge.service.rule;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

/**
 * 연속 기록 계산 (설계 §14-4, Q20 · Q21). 스케줄러 없이 원장 날짜로 읽을 때 계산한다.
 * - 최장 연속 (bestStreak): 원장 날짜에서 하루도 빠지지 않고 이어진 가장 긴 길이. 원장은 추가만 되므로 줄지 않는다 → 진행 값.
 * - 현재 연속 (currentStreak): 기준일에 인정됐으면 기준일부터, 아니면 전날부터 거꾸로 이어진 날 수. 오늘 아직 안 했다고 끊지 않는다.
 * 참여 취소로 하루가 통째로 비면 그날은 원장에 없으므로 연속이 끊긴다.
 */
public final class ChallengeStreak {

    private ChallengeStreak() {
    }

    /** 최장 연속 일수 (날짜가 없으면 0). null 은 무시한다 */
    public static int longest(Collection<LocalDate> dates) {
        Set<LocalDate> sorted = sortedDays(dates);
        int best = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate day : sorted) {
            run = prev != null && prev.plusDays(1).equals(day) ? run + 1 : 1;
            best = Math.max(best, run);
            prev = day;
        }
        return best;
    }

    /** 기준일 기준 현재 연속 일수. 기준일 · 전날 모두 없으면 0 */
    public static int current(Collection<LocalDate> dates, LocalDate reference) {
        Set<LocalDate> days = sortedDays(dates);
        LocalDate cursor = days.contains(reference) ? reference : reference.minusDays(1);
        int run = 0;
        while (days.contains(cursor)) {
            run++;
            cursor = cursor.minusDays(1);
        }
        return run;
    }

    private static Set<LocalDate> sortedDays(Collection<LocalDate> dates) {
        Set<LocalDate> set = new TreeSet<>();
        for (LocalDate d : dates) {
            if (d != null) {
                set.add(d);
            }
        }
        return set;
    }
}
