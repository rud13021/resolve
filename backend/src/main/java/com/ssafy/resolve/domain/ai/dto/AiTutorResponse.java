package com.ssafy.resolve.domain.ai.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AiTutorResponse(
        Long coachingId,
        Long problemId,
        Long detailId,
        String usedModel,
        List<Integer> tracedConceptIds,
        List<FastApiDtos.PrereqNode> prerequisiteTree,
        String aiFeedback,
        LocalDateTime createdAt
) {
}