package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import java.time.LocalDateTime;
import java.util.List;

/** SOLVE_COUNT (제출) · CORRECT_COUNT (정답 제출): 문제 단위 P:{problemId} */
final class ProblemRule extends CountingRule {

    private final GoalType type;
    private final boolean correctOnly;

    ProblemRule(ChallengeProgressMapper progressMapper, GoalType type, boolean correctOnly) {
        super(progressMapper);
        this.type = type;
        this.correctOnly = correctOnly;
    }

    @Override
    public GoalType type() {
        return type;
    }

    @Override
    public boolean listensTo(ProgressEvent event) {
        return event.kind() == ProgressEvent.Kind.PROBLEM_SUBMITTED && (!correctOnly || event.correct());
    }

    @Override
    public String unitOf(ProgressEvent event, Challenge challenge, ChallengeParticipant participant) {
        return GoalType.problemUnit(event.problemId());
    }

    @Override
    public List<ProgressUnit> resyncUnits(Challenge challenge, ChallengeParticipant participant,
                                          LocalDateTime from, LocalDateTime to) {
        return progressMapper.findProblemUnits(participant.getMemberId(), from, to, correctOnly,
                challenge.categoryFilter());
    }
}
