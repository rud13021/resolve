package com.ssafy.resolve.domain.ai.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public final class FastApiDtos {

    private FastApiDtos() {
    }

    public record PrereqNode(
            @JsonAlias("concept_id") Integer conceptId,
            String name,
            String semester,
            String description,
            int depth
    ) {
    }

    public record TutorResponse(
            @JsonProperty("problem_id") Long problemId,
            @JsonProperty("used_model") String usedModel,
            @JsonProperty("traced_concept_ids") List<Integer> tracedConceptIds,
            @JsonProperty("prerequisite_tree") List<PrereqNode> prerequisiteTree,
            @JsonProperty("ai_feedback") String aiFeedback
    ) {
    }

    public record VisionResponse(
            @JsonProperty("problem_id") Long problemId,
            @JsonProperty("used_model") String usedModel,
            @JsonProperty("traced_concept_ids") List<Integer> tracedConceptIds,
            @JsonProperty("ocr_extracted_text") String ocrExtractedText,
            @JsonProperty("is_correct") boolean isCorrect,
            @JsonProperty("partial_score") Integer partialScore,
            @JsonProperty("error_step") String errorStep,
            @JsonProperty("ai_feedback") String aiFeedback
    ) {
    }

    public record WeeklyReportResponse(
            @JsonProperty("member_id") Long memberId,
            @JsonProperty("used_model") String usedModel,
            @JsonProperty("week_start_date") String weekStartDate,
            @JsonProperty("week_end_date") String weekEndDate,
            @JsonProperty("weak_category") String weakCategory,
            @JsonProperty("root_concept_id") Integer rootConceptId,
            @JsonProperty("root_concept_name") String rootConceptName,
            @JsonProperty("summary_json") JsonNode summaryJson,
            @JsonProperty("ai_report_content") String aiReportContent
    ) {
    }
}