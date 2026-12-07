package com.ssafy.resolve.domain.study.dto;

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
public class StudyLog {
    private Long logId;
    private Long memberId;
    private LocalDate studyDate;
    private String title;
    private String memo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}