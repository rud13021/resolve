package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;

/** 참여 취소 결과. 진행도는 남는다. status 는 항상 DROPPED */
public record ChallengeLeaveResponse(String status, int currentCount, BigDecimal progressRate) {
}
