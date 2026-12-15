package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 목록 · 상세 조회 결과 1행 (Mapper → 서비스에서 응답으로 조립). 단계 · 남은 일수 · 표시 상태는 서비스가 계산한다.
 * creatorNickname 은 탈퇴한 회원이면 "탈퇴한 회원" 으로 내려온다. my* 는 로그인한 회원의 참여 정보(없으면 null)다.
 */
@Getter
@Setter
@NoArgsConstructor
public class ChallengeRow {
    private Long challengeId;
    private Long creatorId;
    private String creatorNickname;
    private boolean creatorWithdrawn;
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
    private int participantCount;

    private Long myParticipantId;
    private String myStatus;
    private Integer myCurrentCount;
    private BigDecimal myProgressRate;
    private LocalDateTime myJoinedAt;
    private LocalDateTime myCountingSince;
    private LocalDateTime myCompletedAt;
}
