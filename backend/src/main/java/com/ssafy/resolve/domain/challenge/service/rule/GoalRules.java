package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 유형별 규칙 모음. 모든 GoalType 에 규칙이 하나씩 있어야 한다 (없으면 시작할 때 실패). */
public final class GoalRules {

    private final Map<GoalType, GoalRule> rules;

    private GoalRules(List<GoalRule> list) {
        Map<GoalType, GoalRule> map = new EnumMap<>(GoalType.class);
        list.forEach(rule -> map.put(rule.type(), rule));
        for (GoalType type : GoalType.values()) {
            if (!map.containsKey(type)) {
                throw new IllegalStateException("규칙이 없는 목표 유형: " + type);
            }
        }
        this.rules = map;
    }

    public static GoalRules defaults(ChallengeProgressMapper progressMapper) {
        return new GoalRules(List.of(
                new ProblemRule(progressMapper, GoalType.SOLVE_COUNT, false),
                new ProblemRule(progressMapper, GoalType.CORRECT_COUNT, true),
                new DayRule(progressMapper, GoalType.STUDY_DAYS),
                new WrongResolveRule(progressMapper),
                new StreakRule(progressMapper)));
    }

    public GoalRule of(GoalType type) {
        return rules.get(type);
    }

    /** 이 사건을 듣는 유형 이름 (대상 챌린지 잠금 쿼리의 goal_type IN 목록) */
    public List<String> typesListeningTo(ProgressEvent event) {
        return rules.values().stream().filter(rule -> rule.listensTo(event)).map(rule -> rule.type().name())
                .toList();
    }
}
