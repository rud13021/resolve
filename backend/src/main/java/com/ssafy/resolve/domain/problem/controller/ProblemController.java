package com.ssafy.resolve.domain.problem.controller;

import com.ssafy.resolve.domain.problem.dto.ConceptNodeResponse;
import com.ssafy.resolve.domain.problem.dto.DiagnosticSetResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemListItemResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemRecommendResponse;
import com.ssafy.resolve.domain.problem.service.ProblemService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "문제 은행", description = "문제 필터 조회 · 선수 개념 구멍 지도 · 쌍둥이/징검다리 추천 · 3분 진단")
@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemController {

    private final ProblemService problemService;

    @Operation(summary = "문제 목록 조회", description = "학교급 · 학년 · 영역 · 난이도 · 유형 · 개념ID · 키워드로 필터링합니다.")
    @GetMapping
    public ApiResponse<PageResponse<ProblemListItemResponse>> getProblems(
            @RequestParam(required = false) String school,
            @RequestParam(required = false) String grade,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String problemType,
            @RequestParam(required = false) Integer conceptId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(problemService.getProblems(
                school, grade, category, difficulty, problemType, conceptId, keyword, page, size));
    }

    @Operation(summary = "문제 필터 메타데이터", description = "학교급 · 수학 영역 · 난이도 · 문항 유형 선택지 목록을 반환합니다.")
    @GetMapping("/filters")
    public ApiResponse<Map<String,List<String>>> getFilterOptions() {
        return ApiResponse.ok(problemService.getFilterOptions());
    }

    @Operation(summary = "3분 빠른 개념 진단 (5문항)", description = "회원 학교급(또는 school 파라미터) 기준 영역별 5문항을 추출합니다.")
    @GetMapping("/diagnostic")
    public ApiResponse<DiagnosticSetResponse> getDiagnosticSet(
            @RequestParam(required = false) String school,
            @LoginMember(required = false) Long memberId) {
        return ApiResponse.ok(problemService.getDiagnosticSet(school, memberId));
    }

    @Operation(summary = "문제 상세 조회", description = "includeAnswer=false(기본)이면 정답과 모범 해설을 숨깁니다. 제출 기록이 있는 회원에게만 정답과 해설을 제공합니다.")
    @GetMapping("/{problemId}")
    public ApiResponse<ProblemDetailResponse> getProblem(
            @PathVariable Long problemId,
            @RequestParam(defaultValue = "false") boolean includeAnswer,
            @LoginMember(required = false) Long memberId) {
        return ApiResponse.ok(problemService.getProblem(problemId, includeAnswer, memberId));
    }

    @Operation(summary = "문제 선수 개념 트리 (구멍 지도)", description = "핵심 개념(depth 0)과 선수 개념(depth 1~3) 및 회원의 개념별 풀이 상태를 반환합니다.")
    @GetMapping("/{problemId}/concepts")
    public ApiResponse<List<ConceptNodeResponse>> getConceptTree(
            @PathVariable Long problemId,
            @LoginMember(required = false) Long memberId) {
        return ApiResponse.ok(problemService.getConceptTree(problemId, memberId));
    }

    @Operation(summary = "쌍둥이 & 징검다리 문제 추천", description = "동일 개념(쌍둥이) 및 선수 개념 쉬운 문항(징검다리)을 추천합니다.")
    @GetMapping("/{problemId}/recommend")
    public ApiResponse<ProblemRecommendResponse> getRecommendations(
            @PathVariable Long problemId,
            @LoginMember(required = false) Long memberId) {
        return ApiResponse.ok(problemService.getRecommendations(problemId, memberId));
    }
}