package com.ssafy.resolve.domain.problem.dto;

import java.util.List;

public record ProblemRecommendResponse(
        Long problemId,
        ConceptSummaryResponse coreConcept,
        List<ConceptNodeResponse> prerequisiteTree,
        List<ProblemListItemResponse> twinProblems,
        List<ProblemListItemResponse> steppingStoneProblems
) {
}