package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import java.time.LocalDateTime;
import java.util.List;

/** WRONG_RESOLVE: 오답 단위 W:{detailId}. 극복 시각이 기록되지 않아 재동기화 백필은 하지 않는다 (Q5) */
final class WrongResolveRule extends CountingRule {

    WrongResolveRule(ChallengeProgressMapper progressMapper) {
        super(progressMapper);
    }

    @Override
    public GoalType type() {
        return GoalType.WRONG_RESOLVE;
    }

    @Override
    public boolean listensTo(ProgressEvent event) {
        return event.kind() == ProgressEvent.Kind.WRONG_NOTE_RESOLVED;
    }

    @Override
    public String unitOf(ProgressEvent event, Challenge challenge, ChallengeParticipant participant) {
        return GoalType.wrongNoteUnit(event.sourceDetailId());
    }

    @Override
    public List<ProgressUnit> resyncUnits(Challenge challenge, ChallengeParticipant participant,
                                          LocalDateTime from, LocalDateTime to) {
        return List.of();
    }
}
