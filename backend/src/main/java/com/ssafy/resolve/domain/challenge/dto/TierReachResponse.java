package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDateTime;

/** 상세의 등급 도달 기록 1건. reachedAt 이 null 이면 007 이관분 (시각 모름) */
public record TierReachResponse(String tier, LocalDateTime reachedAt) {
}
