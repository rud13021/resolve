package com.ssafy.resolve.domain.challenge.dto;

/** 참여 저장 상태 (challenge_participant.status). 저장 값은 이 3종뿐이다. FAILED 는 DisplayStatus 로만 계산한다. */
public enum ParticipantStatus {
    IN_PROGRESS,
    COMPLETED,
    DROPPED;

    /** 3종 밖의 값이면 null */
    public static ParticipantStatus parse(String value) {
        if (value == null) {
            return null;
        }
        for (ParticipantStatus status : values()) {
            if (status.name().equals(value.trim())) {
                return status;
            }
        }
        return null;
    }
}
