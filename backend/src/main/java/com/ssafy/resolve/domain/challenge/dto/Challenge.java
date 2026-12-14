package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** challenge 테이블 1행 (저장 · 잠금 · 권한 확인용). category 는 '전체' 또는 math_problems.category 값이다. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Challenge {

    /** "전체 영역" 예약어. 이 값이면 모든 영역의 문제를 센다. */
    public static final String ALL_CATEGORY = "전체";

    private Long challengeId;
    private Long creatorId;
    private String title;
    private String description;
    private String category;
    private String goalType;
    private Integer targetCount;
    private Integer dailyMin;
    private Integer maxParticipants;
    private String imageUrl;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean official;
    private LocalDateTime createdAt;

    public GoalType goalTypeEnum() {
        return GoalType.parse(goalType);
    }

    public ChallengePhase phase(LocalDate today) {
        return ChallengePhase.from(startDate, endDate, today);
    }

    /** 영역 필터용. '전체'면 null (SQL 에서 영역 조건을 붙이지 않는다) */
    public String categoryFilter() {
        return category == null || category.isBlank() || ALL_CATEGORY.equals(category) ? null : category;
    }
}
