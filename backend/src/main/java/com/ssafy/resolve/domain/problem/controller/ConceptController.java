package com.ssafy.resolve.domain.problem.controller;

import com.ssafy.resolve.domain.problem.dto.ConceptDetailResponse;
import com.ssafy.resolve.domain.problem.service.ProblemService;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "수학 개념", description = "단일 개념 상세 및 직계 선수/후속 개념 조회")
@RestController
@RequestMapping("/api/concepts")
@RequiredArgsConstructor
public class ConceptController {

    private final ProblemService problemService;

    @Operation(summary = "개념 상세 조회", description = "개념 설명, 직계 선수/후속 개념, 관련 대표 문제 5건을 반환합니다.")
    @GetMapping("/{conceptId}")
    public ApiResponse<ConceptDetailResponse> getConcept(@PathVariable Integer conceptId) {
        return ApiResponse.ok(problemService.getConceptDetail(conceptId));
    }
}