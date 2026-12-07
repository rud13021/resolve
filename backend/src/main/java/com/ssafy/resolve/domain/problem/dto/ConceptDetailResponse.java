package com.ssafy.resolve.domain.problem.dto;

import java.util.List;

public record ConceptDetailResponse(
        ConceptSummaryResponse concept,
        List<ConceptSummaryResponse> prerequisites,
        List<ConceptSummaryResponse> nextConcepts,
        List<ProblemListItemResponse> relatedProblems
) {
}