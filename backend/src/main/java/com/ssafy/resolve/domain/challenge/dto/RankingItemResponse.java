package com.ssafy.resolve.domain.challenge.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 상세 랭킹 1행. DROPPED · 탈퇴 회원은 랭킹에 나오지 않는다. followedByMe · followsMe 는 회원 검색 · 팔로우 목록과 같은 뜻이다. */
public record RankingItemResponse(
        int rank,
        WriterResponse member,
        int currentCount,
        BigDecimal progressRate,
        String status,
        String displayStatus,
        LocalDateTime completedAt,
        boolean followedByMe,
        boolean followsMe,
        String tier
) {
}
