package com.ssafy.resolve.domain.dashboard.dto;

public record WeakConceptResponse(
        Integer conceptId,
        String conceptName,
        String semester,
        String category,
        int wrongCount,
        int solvedCount,
        double accuracyRate,
        Integer rootPrereqConceptId,
        String rootPrereqConceptName,
        String rootPrereqSemester
) {
}