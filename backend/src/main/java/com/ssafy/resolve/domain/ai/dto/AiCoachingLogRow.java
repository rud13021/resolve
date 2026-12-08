package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AiCoachingLogRow {
    private Long coachingId;
    private Long memberId;
    private Long detailId;
    private Long problemId;
    private String problemCode;
    private String school;
    private String grade;
    private String category;
    private Integer conceptId;
    private String conceptName;
    private String coachingType;
    private String handwritingImageUrl;
    private String ocrExtractedText;
    private String tracedConceptIds;
    private String aiFeedback;
    private Integer partialScore;
    private LocalDateTime createdAt;
}