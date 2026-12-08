package com.ssafy.resolve.domain.trail.dto;

import java.util.List;

public record TrailDetailResponse(
        String category,
        String school,
        int totalConcepts,
        int masteredConcepts,
        int weakConcepts,
        double progressRate,
        Integer nextStepConceptId,
        List<TrailConceptNodeResponse> nodes
) {
}