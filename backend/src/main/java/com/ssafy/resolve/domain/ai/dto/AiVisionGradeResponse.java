package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AiVisionGradeResponse(
        Long coachingId,
        Long problemId,
        Long detailId,
        String usedModel,
        List<Integer> tracedConceptIds,
        String ocrExtractedText,
        boolean correct,
        Integer partialScore,
        String errorStep,
        String aiFeedback,
        LocalDateTime createdAt
) {
}