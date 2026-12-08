package com.ssafy.resolve.domain.ai.dto;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record AiWeeklyReportResponse(
        Long reportId,
        LocalDate weekStartDate,
        LocalDate weekEndDate,
        String weakCategory,
        Integer rootConceptId,
        String rootConceptName,
        String rootConceptSemester,
        JsonNode summary,
        String aiReportContent,
        String usedModel,
        LocalDateTime createdAt
) {
}