package com.ssafy.resolve.domain.report.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** problem_report 테이블 저장용 (insert 후 problemReportId 가 채워진다) */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProblemReport {
    private Long problemReportId;
    private Long problemId;
    private Long reporterId;
    private String reason;
}
