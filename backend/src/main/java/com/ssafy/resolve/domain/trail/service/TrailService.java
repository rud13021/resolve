package com.ssafy.resolve.domain.trail.service;

import com.ssafy.resolve.domain.problem.dto.ConceptSummaryResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.trail.dto.TrailConceptNodeResponse;
import com.ssafy.resolve.domain.trail.dto.TrailDetailResponse;
import com.ssafy.resolve.domain.trail.dto.TrailNodeDetailResponse;
import com.ssafy.resolve.domain.trail.dto.TrailNodeProblemResponse;
import com.ssafy.resolve.domain.trail.dto.TrailSummaryResponse;
import com.ssafy.resolve.domain.trail.mapper.TrailMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrailService {

    private final TrailMapper trailMapper;
    private final ProblemMapper problemMapper;

    public List<TrailSummaryResponse> getTrails(Long memberId, String school) {
        List<Map<String, Object>> rows = trailMapper.findTrailConceptNodes(null, school, memberId);
        if (rows.isEmpty()) {
            return List.of();
        }

        Map<String, List<TrailConceptNodeResponse>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String category = (String) row.get("category");
            List<TrailConceptNodeResponse> list = grouped.computeIfAbsent(category, k -> new ArrayList<>());
            list.add(toConceptNode(list.size() + 1, row));
        }

        // 취약 개념이 가장 많은 영역(없으면 진행률이 가장 낮은 영역)을 추천 트레일로 선정
        String recommendedCategory = grouped.entrySet().stream()
                .max(Comparator
                        .comparingInt((Map.Entry<String, List<TrailConceptNodeResponse>> e) ->
                                (int) e.getValue().stream().filter(n -> "WEAK".equals(n.masteryStatus())).count())
                        .thenComparingDouble(e -> -calculateProgressRate(e.getValue())))
                .map(Map.Entry::getKey)
                .orElse(null);

        List<TrailSummaryResponse> summaries = new ArrayList<>();
        for (Map.Entry<String, List<TrailConceptNodeResponse>> entry : grouped.entrySet()) {
            String category = entry.getKey();
            List<TrailConceptNodeResponse> nodes = entry.getValue();
            int totalConcepts = nodes.size();
            int masteredConcepts = (int) nodes.stream().filter(n -> "MASTERED".equals(n.masteryStatus())).count();
            int weakConcepts = (int) nodes.stream().filter(n -> "WEAK".equals(n.masteryStatus())).count();
            int totalProblems = nodes.stream().mapToInt(TrailConceptNodeResponse::problemCount).sum();
            double progressRate = calculateProgressRate(nodes);
            TrailConceptNodeResponse nextNode = pickNextNode(nodes);

            summaries.add(new TrailSummaryResponse(
                    category,
                    totalConcepts,
                    masteredConcepts,
                    weakConcepts,
                    totalProblems,
                    progressRate,
                    category.equals(recommendedCategory),
                    nextNode != null ? nextNode.conceptId() : null,
                    nextNode != null ? nextNode.conceptName() : null
            ));
        }
        return summaries;
    }

    public TrailDetailResponse getTrailDetail(Long memberId, String category, String school) {
        List<Map<String, Object>> rows = trailMapper.findTrailConceptNodes(category, school, memberId);
        if (rows.isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        List<TrailConceptNodeResponse> nodes = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            nodes.add(toConceptNode(i + 1, rows.get(i)));
        }

        int mastered = (int) nodes.stream().filter(n -> "MASTERED".equals(n.masteryStatus())).count();
        int weak = (int) nodes.stream().filter(n -> "WEAK".equals(n.masteryStatus())).count();
        TrailConceptNodeResponse nextNode = pickNextNode(nodes);

        return new TrailDetailResponse(
                category,
                school,
                nodes.size(),
                mastered,
                weak,
                calculateProgressRate(nodes),
                nextNode != null ? nextNode.conceptId() : null,
                nodes
        );
    }

    public TrailNodeDetailResponse getTrailNodeDetail(Long memberId, Integer conceptId, String school) {
        ConceptSummaryResponse concept = problemMapper.findConceptById(conceptId);
        if (concept == null) {
            throw new BusinessException(ErrorCode.CONCEPT_NOT_FOUND);
        }
        List<ConceptSummaryResponse> prereqs = problemMapper.findDirectPrerequisites(conceptId);
        List<ConceptSummaryResponse> nextConcepts = problemMapper.findDirectNextConcepts(conceptId);
        List<TrailNodeProblemResponse> problems = trailMapper.findTrailNodeProblems(conceptId, school, memberId);

        int total = problems.size();
        int solved = (int) problems.stream().filter(TrailNodeProblemResponse::solved).count();
        int mastered = (int) problems.stream().filter(TrailNodeProblemResponse::everCorrect).count();
        double completionRate = total == 0 ? 0.0 : round1(mastered * 100.0 / total);

        return new TrailNodeDetailResponse(
                concept,
                total,
                solved,
                mastered,
                completionRate,
                prereqs,
                nextConcepts,
                problems
        );
    }

    private TrailConceptNodeResponse toConceptNode(int stepOrder, Map<String, Object> row) {
        int solvedCount = toInt(row.get("solvedCount"));
        int correctCount = toInt(row.get("correctCount"));
        double accuracyRate = solvedCount == 0 ? 0.0 : round1(correctCount * 100.0 / solvedCount);
        String masteryStatus;
        if (solvedCount == 0) {
            masteryStatus = "UNTRIED";
        } else if (accuracyRate >= 70.0) {
            masteryStatus = "MASTERED";
        } else {
            masteryStatus = "WEAK";
        }

        return new TrailConceptNodeResponse(
                stepOrder,
                toInt(row.get("conceptId")),
                (String) row.get("conceptName"),
                (String) row.get("school"),
                (String) row.get("grade"),
                (String) row.get("semester"),
                (String) row.get("chapter"),
                (String) row.get("description"),
                toInt(row.get("problemCount")),
                solvedCount,
                correctCount,
                accuracyRate,
                masteryStatus,
                toInt(row.get("prerequisiteCount"))
        );
    }

    private TrailConceptNodeResponse pickNextNode(List<TrailConceptNodeResponse> nodes) {
        return nodes.stream()
                .filter(n -> "WEAK".equals(n.masteryStatus()))
                .findFirst()
                .orElseGet(() -> nodes.stream()
                        .filter(n -> "UNTRIED".equals(n.masteryStatus()))
                        .findFirst()
                        .orElse(null));
    }

    private double calculateProgressRate(List<TrailConceptNodeResponse> nodes) {
        if (nodes.isEmpty()) {
            return 0.0;
        }
        long mastered = nodes.stream().filter(n -> "MASTERED".equals(n.masteryStatus())).count();
        return round1(mastered * 100.0 / nodes.size());
    }

    private int toInt(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}