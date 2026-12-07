package com.ssafy.resolve.domain.problem.dto;

public record ConceptSummaryResponse(
        Integer conceptId,
        String name,
        String semester,
        String description,
        String chapter
) {
}