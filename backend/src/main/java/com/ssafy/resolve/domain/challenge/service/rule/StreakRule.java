package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;

/**
 * STREAK_SOLVE (N일 연속 문제 풀기, 설계 §14-4): 날짜 인정은 STUDY_DAYS 와 같고(D:날짜, dailyMin),
 * 진행 값은 원장 날짜의 <b>최장 연속 일수</b>다. 불변식: current_count = LEAST(최장 연속, target).
 */
final class StreakRule extends DayRule {

    StreakRule(ChallengeProgressMapper progressMapper) {
        super(progressMapper, GoalType.STREAK_SOLVE);
    }

    /** 오늘 날짜 단위가 새로 들어갔을 때만 불린다. 원장 날짜(최대 90행)로 최장 연속을 다시 잰다 */
    @Override
    public int countAfterInsert(Challenge challenge, ChallengeParticipant participant) {
        return measure(challenge, participant);
    }

    @Override
    public int measure(Challenge challenge, ChallengeParticipant participant) {
        return ChallengeStreak.longest(progressMapper.findLedgerDates(participant.getParticipantId()));
    }
}
