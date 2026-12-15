package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;

/** 수량형 공통: 진행 값 = 원장 행 수 (설계 §5-4). 새 단위 1개면 +1 */
abstract class CountingRule implements GoalRule {

    protected final ChallengeProgressMapper progressMapper;

    protected CountingRule(ChallengeProgressMapper progressMapper) {
        this.progressMapper = progressMapper;
    }

    @Override
    public int countAfterInsert(Challenge challenge, ChallengeParticipant participant) {
        return participant.getCurrentCount() + 1;
    }

    @Override
    public int measure(Challenge challenge, ChallengeParticipant participant) {
        return progressMapper.countProgress(participant.getParticipantId());
    }
}
