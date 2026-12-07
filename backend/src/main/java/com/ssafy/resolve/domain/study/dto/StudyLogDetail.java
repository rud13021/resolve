package com.ssafy.resolve.domain.study.dto;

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
public class StudyLogDetail {
    private Long detailId;
    private Long logId;
    private Long memberId;
    private Long problemId;
    private String submittedAnswer;
    private boolean correct;
    private boolean wrongNote;
    private boolean resolved;
    private String wrongReason;
    private String wrongMemo;
    private Integer solvedSeconds;
    private LocalDateTime solvedAt;
}