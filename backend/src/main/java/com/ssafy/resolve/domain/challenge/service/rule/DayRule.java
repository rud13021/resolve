package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 날짜 단위 D:{yyyy-MM-dd}: 그날(KST) [max(00:00, counting_since), 다음 날 00:00) 사이 서로 다른 문제가 dailyMin 개 이상이면 인정.
 * STUDY_DAYS 는 인정된 날의 수를 세고, STREAK_SOLVE(StreakRule)는 최장 연속 일수를 잰다.
 */
class DayRule extends CountingRule {

    private final GoalType type;

    DayRule(ChallengeProgressMapper progressMapper, GoalType type) {
        super(progressMapper);
        this.type = type;
    }

    @Override
    public GoalType type() {
        return type;
    }

    @Override
    public boolean listensTo(ProgressEvent event) {
        return event.kind() == ProgressEvent.Kind.PROBLEM_SUBMITTED;
    }

    @Override
    public String unitOf(ProgressEvent event, Challenge challenge, ChallengeParticipant participant) {
        LocalDate today = event.today();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime since = participant.getCountingSince();
        LocalDateTime from = since != null && since.isAfter(dayStart) ? since : dayStart;
        int distinct = progressMapper.countDistinctProblemsOn(event.memberId(), from,
                today.plusDays(1).atStartOfDay(), challenge.categoryFilter());
        return distinct >= dailyMin(challenge) ? GoalType.dayUnit(today) : null;
    }

    @Override
    public List<ProgressUnit> resyncUnits(Challenge challenge, ChallengeParticipant participant,
                                          LocalDateTime from, LocalDateTime to) {
        return progressMapper.findDayUnits(participant.getMemberId(), from, to, challenge.categoryFilter(),
                dailyMin(challenge));
    }

    protected static int dailyMin(Challenge challenge) {
        return challenge.getDailyMin() == null ? 1 : challenge.getDailyMin();
    }
}
