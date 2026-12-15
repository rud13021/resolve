package com.ssafy.resolve.domain.payment.service;

import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTierReached;
import com.ssafy.resolve.domain.challenge.service.reward.ChallengeRewardPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 공식 챌린지(is_official = 1) 전용 AI 정밀 첨삭 크레딧 보상 정책.
 * - 유저 개설 챌린지(1문제·1일 완주 반복 등)를 통한 크레딧 어뷰징을 원천 차단한다.
 * - 공식 챌린지 보상: GOLD(75%) 도달 +1 크레딧, 완주(COMPLETED, 100%) +2 크레딧 (총 +3)
 * - @Primary 로 기본 NoRewardPolicy 를 대체하며 challenge 도메인 코드를 수정하지 않는다.
 */
@Slf4j
@Primary
@Component
@RequiredArgsConstructor
public class ChallengeAiCreditRewardPolicy implements ChallengeRewardPolicy {

    public static final int OFFICIAL_GOLD_CREDITS = 1;
    public static final int OFFICIAL_COMPLETE_CREDITS = 2;

    private final PaymentService paymentService;

    @Override
    public void onTierReached(ChallengeTierReached reached) {
        if (reached == null || !reached.official()) {
            return;
        }
        if ("GOLD".equals(reached.tier())) {
            paymentService.grantAiCredits(reached.memberId(), OFFICIAL_GOLD_CREDITS);
            log.info("공식 챌린지 GOLD 달성 AI 크레딧 지급: memberId={}, challengeId={}, +{}",
                    reached.memberId(), reached.challengeId(), OFFICIAL_GOLD_CREDITS);
        }
    }

    @Override
    public void onChallengeCompleted(ChallengeCompletion completion) {
        if (completion == null || !completion.official()) {
            return;
        }
        paymentService.grantAiCredits(completion.memberId(), OFFICIAL_COMPLETE_CREDITS);
        log.info("공식 챌린지 완주 AI 크레딧 지급: memberId={}, challengeId={}, +{}",
                completion.memberId(), completion.challengeId(), OFFICIAL_COMPLETE_CREDITS);
    }
}