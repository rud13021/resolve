package com.ssafy.resolve.domain.problem.service;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.problem.dto.ConceptDetailResponse;
import com.ssafy.resolve.domain.problem.dto.ConceptNodeResponse;
import com.ssafy.resolve.domain.problem.dto.ConceptSummaryResponse;
import com.ssafy.resolve.domain.problem.dto.DiagnosticSetResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemListItemResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemRecommendResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemSearchCondition;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProblemService {

    private final ProblemMapper problemMapper;
    private final MemberMapper memberMapper;

    public PageResponse<ProblemListItemResponse> getProblems(
            String school, String grade, String category, String difficulty,
            String problemType, Integer conceptId, String keyword, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        ProblemSearchCondition condition = new ProblemSearchCondition(
                school, grade, category, difficulty, problemType, conceptId,
                keyword != null ? keyword.trim() : null,
                safeSize, safePage * safeSize
        );
        List<ProblemListItemResponse> content = problemMapper.findAll(condition);
        long total = problemMapper.countAll(condition);
        return PageResponse.of(content, safePage, safeSize, total);
    }

    public Map<String, List<String>> getFilterOptions() {
        return Map.of(
                "schools", problemMapper.findDistinctSchools(),
                "categories", problemMapper.findDistinctCategories(),
                "difficulties", List.of("하", "중", "상"),
                "problemTypes", List.of("객관식", "주관식")
        );
    }

    /** 정답 · 해설은 요청한 회원이 이 문제를 한 번이라도 제출했을 때만 넣는다. */
    public ProblemDetailResponse getProblem(Long problemId, boolean includeAnswer, Long memberId) {
        ProblemDetailResponse problem = problemMapper.findById(problemId);
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        boolean answerAllowed = includeAnswer && memberId != null
                && problemMapper.existsSubmission(memberId, problemId);
        return answerAllowed ? problem : problem.withoutAnswer();
    }

    public List<ConceptNodeResponse> getConceptTree(Long problemId, Long memberId) {
        ProblemDetailResponse problem = problemMapper.findById(problemId);
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        return buildConceptNodes(problem.conceptId(), memberId);
    }

    public ProblemRecommendResponse getRecommendations(Long problemId, Long memberId) {
        ProblemDetailResponse problem = problemMapper.findById(problemId);
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        ConceptSummaryResponse coreConcept = normalizeConcept(problemMapper.findConceptById(problem.conceptId()));
        List<ConceptNodeResponse> tree = buildConceptNodes(problem.conceptId(), memberId);

        List<ProblemListItemResponse> twins = problemMapper.findTwinProblems(problemId, problem.conceptId(), 3);
        List<Integer> prereqIds = tree.stream()
                .filter(node -> node.depth() >= 1)
                .map(ConceptNodeResponse::conceptId)
                .toList();
        List<ProblemListItemResponse> steppingStones = prereqIds.isEmpty()
                ? List.of()
                : problemMapper.findSteppingStoneProblems(prereqIds, 3);
        
        // 중1 문제처럼 선수 개념이 전부 초등 개념이라 매칭 문제가 없을 때 같은 영역의 기초 문제로 폴백
        if (steppingStones.isEmpty()) {
            steppingStones = problemMapper.findFallbackSteppingStones(
                    problem.category(), problemId, problem.conceptId(), 3);
        }
        
        return new ProblemRecommendResponse(problemId, coreConcept, tree, twins, steppingStones);
    }

    public DiagnosticSetResponse getDiagnosticSet(String school, Long memberId) {
        String targetSchool = school;
        String targetGrade = null;
        if ((targetSchool == null || targetSchool.isBlank()) && memberId != null) {
            Member member = memberMapper.findById(memberId);
            if (member != null) {
                targetSchool = member.getSchoolLevel();
                targetGrade = member.getGrade();
            }
        }
        if (targetSchool == null || targetSchool.isBlank()) {
            targetSchool = "고등학교";
        }
        List<ProblemDetailResponse> problems = problemMapper.findDiagnosticProblems(targetSchool, 5).stream()
                .map(ProblemDetailResponse::withoutAnswer)
                .toList();
        return new DiagnosticSetResponse(targetSchool, targetGrade, problems.size(), problems);
    }

    public ConceptDetailResponse getConceptDetail(Integer conceptId) {
        ConceptSummaryResponse concept = normalizeConcept(problemMapper.findConceptById(conceptId));
        if (concept == null) {
            throw new BusinessException(ErrorCode.CONCEPT_NOT_FOUND);
        }
        return new ConceptDetailResponse(
                concept,
                problemMapper.findDirectPrerequisites(conceptId).stream()
                        .map(this::normalizeConcept)
                        .toList(),
                problemMapper.findDirectNextConcepts(conceptId).stream()
                        .map(this::normalizeConcept)
                        .toList(),
                problemMapper.findProblemsByConceptId(conceptId, 5)
        );
    }

    private List<ConceptNodeResponse> buildConceptNodes(Integer rootConceptId, Long memberId) {
        return problemMapper.findConceptTreeWithStatus(rootConceptId, memberId).stream()
                .map(row -> ConceptNodeResponse.withStatus(
                        ((Number) row.get("conceptId")).intValue(),
                        (String) row.get("name"),
                        (String) row.get("semester"),
                        normalizeNewlines((String) row.get("description")),
                        (String) row.get("chapter"),
                        ((Number) row.get("depth")).intValue(),
                        row.get("parentConceptId") != null ? ((Number) row.get("parentConceptId")).intValue() : null,
                        ((Number) row.get("solvedCount")).intValue(),
                        ((Number) row.get("correctCount")).intValue()
                ))
                .toList();
    }
    
    private String normalizeNewlines(String text) {
        return text == null ? null : text.replace("\\n", "\n");
    }
    
    private ConceptSummaryResponse normalizeConcept(ConceptSummaryResponse c) {
        if (c == null) return null;
        return new ConceptSummaryResponse(
                c.conceptId(), c.name(), c.semester(),
                normalizeNewlines(c.description()), c.chapter()
        );
    }
}