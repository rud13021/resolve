package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AiCoachingLogResponse(
        Long coachingId,
        Long detailId,
        Long problemId,
        String problemCode,
        String school,
        String grade,
        String category,
        Integer conceptId,
        String conceptName,
        String coachingType,
        String handwritingImageUrl,
        String ocrExtractedText,
        List<Integer> tracedConceptIds,
        String aiFeedback,
        Integer partialScore,
        LocalDateTime createdAt
) {
}