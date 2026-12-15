package com.ssafy.resolve.domain.payment.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTierReached;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChallengeAiCreditRewardPolicyTest {

    private PaymentService paymentService;
    private ChallengeAiCreditRewardPolicy policy;

    @BeforeEach
    void setUp() {
        paymentService = mock(PaymentService.class);
        policy = new ChallengeAiCreditRewardPolicy(paymentService);
    }

    @Test
    void 공식_챌린지_GOLD_도달시_1크레딧_지급() {
        policy.onTierReached(new ChallengeTierReached(1L, 10L, 100L, true, "GOLD", LocalDateTime.now()));
        verify(paymentService).grantAiCredits(100L, 1);
    }

    @Test
    void 공식_챌린지_완주시_2크레딧_지급() {
        policy.onChallengeCompleted(new ChallengeCompletion(1L, 10L, 100L, true, LocalDateTime.now()));
        verify(paymentService).grantAiCredits(100L, 2);
    }

    @Test
    void 일반_유저_챌린지는_등급도달과_완주_모두_크레딧_미지급() {
        LocalDateTime now = LocalDateTime.now();
        policy.onTierReached(new ChallengeTierReached(2L, 11L, 100L, false, "GOLD", now));
        policy.onTierReached(new ChallengeTierReached(2L, 11L, 100L, false, "MASTER", now));
        policy.onChallengeCompleted(new ChallengeCompletion(2L, 11L, 100L, false, now));
        verifyNoInteractions(paymentService);
    }

    @Test
    void 공식_챌린지라도_GOLD_외_등급도달은_별도_등급보상_미지급() {
        LocalDateTime now = LocalDateTime.now();
        policy.onTierReached(new ChallengeTierReached(1L, 10L, 100L, true, "BRONZE", now));
        policy.onTierReached(new ChallengeTierReached(1L, 10L, 100L, true, "SILVER", now));
        policy.onTierReached(new ChallengeTierReached(1L, 10L, 100L, true, "MASTER", now));
        verifyNoInteractions(paymentService);
    }
}