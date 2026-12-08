package com.ssafy.resolve.domain.trail.dto;

import com.ssafy.resolve.domain.problem.dto.ConceptSummaryResponse;
import java.util.List;

public record TrailNodeDetailResponse(
        ConceptSummaryResponse concept,
        int totalProblemCount,
        int solvedProblemCount,
        int masteredProblemCount,
        double completionRate,
        List<ConceptSummaryResponse> directPrerequisites,
        List<ConceptSummaryResponse> directNextConcepts,
        List<TrailNodeProblemResponse> problems
) {
}