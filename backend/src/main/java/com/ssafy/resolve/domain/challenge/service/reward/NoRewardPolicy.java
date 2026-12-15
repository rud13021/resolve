package com.ssafy.resolve.domain.challenge.service.reward;

import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import org.springframework.stereotype.Component;

/** 기본 보상 정책: 아무것도 주지 않는다. (완주 보상은 프론트가 계산하는 뱃지뿐) */
@Component
class NoRewardPolicy implements ChallengeRewardPolicy {

    @Override
    public void onChallengeCompleted(ChallengeCompletion completion) {
        // 보상 없음
    }
}
