package com.ssafy.resolve.domain.challenge.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 챌린지 목록의 1건 (설계 §4-4).
 * status: 단계 (ongoing / upcoming / ended), daysLeft: ongoing 은 종료까지 · upcoming 은 시작까지 · ended 는 0.
 * participantCount: IN_PROGRESS + COMPLETED (탈퇴 회원 제외). myParticipation: 비로그인 · 미참여면 null.
 * tierThresholds: 이 챌린지의 등급 기준값 (§14-3).
 */
public record ChallengeSummaryResponse(
        Long challengeId,
        String title,
        String category,
        String goalType,
        int targetCount,
        Integer dailyMin,
        String imageUrl,
        LocalDate startDate,
        LocalDate endDate,
        String status,
        long daysLeft,
        boolean official,
        WriterResponse creator,
        int participantCount,
        Integer maxParticipants,
        MyProgress myParticipation,
        List<ChallengeTier.Threshold> tierThresholds
) {
    /** 목록 카드용 내 진행 */
    public record MyProgress(String status, String displayStatus, int currentCount, BigDecimal progressRate,
                             String tier) {
    }
}
