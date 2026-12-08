package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiWeeklyReport {
    private Long reportId;
    private Long memberId;
    private LocalDate weekStartDate;
    private LocalDate weekEndDate;
    private String weakCategory;
    private Integer rootConceptId;
    private String summaryJson;
    private String aiReportContent;
    private LocalDateTime createdAt;
}