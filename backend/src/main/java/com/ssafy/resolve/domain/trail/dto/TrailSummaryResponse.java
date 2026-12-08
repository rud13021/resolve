package com.ssafy.resolve.domain.trail.dto;

public record TrailSummaryResponse(
        String category,
        int totalConcepts,
        int masteredConcepts,
        int weakConcepts,
        int totalProblems,
        double progressRate,
        boolean recommended,
        Integer nextConceptId,
        String nextConceptName
) {
}