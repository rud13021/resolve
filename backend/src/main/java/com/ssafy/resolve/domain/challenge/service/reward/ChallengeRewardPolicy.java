package com.ssafy.resolve.domain.challenge.service.reward;

import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTierReached;

/**
 * 챌린지 완주 시 부르는 확장 지점 (설계 §5-9, §7-5). 완주 전이(IN_PROGRESS → COMPLETED) 때 같은 트랜잭션에서 정확히 1번 부른다.
 * 지금은 뱃지(프론트 계산)만 주므로 기본 구현은 아무것도 하지 않는다.
 */
public interface ChallengeRewardPolicy {

    void onChallengeCompleted(ChallengeCompletion completion);

    /**
     * 등급(브론즈 · 실버 · 골드 · 마스터)에 처음 닿았을 때 (설계 §14-3). challenge_tier_log 에 새 행이 들어간 단계마다
     * 같은 트랜잭션에서 정확히 1번 부른다. 007 이관분(reached_at NULL)에는 부르지 않는다. 기본은 아무것도 하지 않는다.
     */
    default void onTierReached(ChallengeTierReached reached) {
    }
}
