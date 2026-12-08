package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AiWeeklyReportRow {
    private Long reportId;
    private Long memberId;
    private LocalDate weekStartDate;
    private LocalDate weekEndDate;
    private String weakCategory;
    private Integer rootConceptId;
    private String rootConceptName;
    private String rootConceptSemester;
    private String summaryJson;
    private String aiReportContent;
    private LocalDateTime createdAt;
}