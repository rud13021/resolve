package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/** phase: ongoing / upcoming / ended / null, keyword: 제목 · 개설자 닉네임 부분 일치 */
public record AdminChallengeSearchCondition(
        String phase,
        Boolean official,
        String keyword,
        LocalDate today,
        int size,
        int offset
) {
}
