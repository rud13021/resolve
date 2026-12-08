package com.ssafy.resolve.domain.trail.dto;

public record TrailConceptNodeResponse(
        int stepOrder,
        Integer conceptId,
        String conceptName,
        String school,
        String grade,
        String semester,
        String chapter,
        String description,
        int problemCount,
        int solvedCount,
        int correctCount,
        double accuracyRate,
        String masteryStatus,
        int prerequisiteCount
) {
}