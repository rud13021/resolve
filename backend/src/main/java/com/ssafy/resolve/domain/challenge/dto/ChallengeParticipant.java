package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * challenge_participant 테이블 1행 (회원 × 챌린지).
 * joinedAt 은 최초 참여 시각, countingSince 는 마지막 참여 · 재참여 시각(집계 시작)이다.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChallengeParticipant {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Long participantId;
    private Long challengeId;
    private Long memberId;
    private int currentCount;
    private BigDecimal progressRate;
    private String status;
    private LocalDateTime joinedAt;
    private LocalDateTime countingSince;
    private LocalDateTime completedAt;
    private LocalDateTime droppedAt;

    public ParticipantStatus statusEnum() {
        return ParticipantStatus.parse(status);
    }

    /** 달성률 = ROUND(LEAST(count, target) * 100 / target, 2) (R1) */
    public static BigDecimal progressRate(int count, int target) {
        if (target <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(Math.min(count, target)).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(target), 2, RoundingMode.HALF_UP);
    }
}
