package com.ssafy.resolve.domain.ai.dto;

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
public class AiCoachingLog {
    private Long coachingId;
    private Long memberId;
    private Long detailId;
    private Long problemId;
    private String coachingType;
    private String handwritingImageUrl;
    private String ocrExtractedText;
    private String tracedConceptIds;
    private String aiFeedback;
    private Integer partialScore;
    private LocalDateTime createdAt;
}