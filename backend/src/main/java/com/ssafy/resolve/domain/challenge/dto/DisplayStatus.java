package com.ssafy.resolve.domain.challenge.dto;

/**
 * 참여 표시 상태 (응답 전용, 설계 §2-4). 저장 상태 + 챌린지 단계로 계산한다.
 * IN_PROGRESS 인데 챌린지가 끝났으면 FAILED. 저장 status 는 IN_PROGRESS 그대로 둔다.
 */
public enum DisplayStatus {
    IN_PROGRESS,
    COMPLETED,
    DROPPED,
    FAILED;

    public static DisplayStatus of(String storedStatus, ChallengePhase phase) {
        ParticipantStatus status = ParticipantStatus.parse(storedStatus);
        if (status == null) {
            return null;
        }
        return switch (status) {
            case COMPLETED -> COMPLETED;
            case DROPPED -> DROPPED;
            case IN_PROGRESS -> phase == ChallengePhase.ENDED ? FAILED : IN_PROGRESS;
        };
    }
}
