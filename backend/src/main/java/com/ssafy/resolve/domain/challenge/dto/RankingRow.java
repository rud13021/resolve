package com.ssafy.resolve.domain.challenge.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 랭킹 조회 결과 1행 (Mapper → 서비스에서 RankingItemResponse 로 조립) */
@Getter
@Setter
@NoArgsConstructor
public class RankingRow {
    private int rank;
    private Long memberId;
    private String nickname;
    private int currentCount;
    private BigDecimal progressRate;
    private String status;
    private LocalDateTime completedAt;
    private boolean followedByMe;
    private boolean followsMe;
}
