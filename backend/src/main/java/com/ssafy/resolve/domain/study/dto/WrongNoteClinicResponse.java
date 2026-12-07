package com.ssafy.resolve.domain.study.dto;

import com.ssafy.resolve.domain.problem.dto.ConceptNodeResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemListItemResponse;
import java.util.List;

public record WrongNoteClinicResponse(
        WrongNoteItemResponse wrongNote,
        String choices,
        String solution,
        boolean hasAiDiagnosis,
        List<ConceptNodeResponse> prerequisiteTree,
        List<ProblemListItemResponse> steppingStoneProblems,
        List<ProblemListItemResponse> twinProblems
) {
}