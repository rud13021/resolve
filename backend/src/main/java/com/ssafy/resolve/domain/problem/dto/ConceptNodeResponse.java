package com.ssafy.resolve.domain.problem.dto;

/**
 * masteryStatus:
 * - MASTERED: 해당 개념 문제 풀이 이력이 있고 정답률 70% 이상 (초록)
 * - WEAK:     풀이 이력이 있으나 정답률 70% 미만 (빨강/주황)
 * - UNTRIED:  아직 풀어보지 않은 개념 (회색/노랑)
 */
public record ConceptNodeResponse(
        Integer conceptId,
        String name,
        String semester,
        String description,
        String chapter,
        int depth,
        Integer parentConceptId,
        int solvedCount,
        int correctCount,
        String masteryStatus
) {
    public static ConceptNodeResponse withStatus(
            Integer conceptId, String name, String semester, String description, String chapter,
            int depth, Integer parentConceptId, int solvedCount, int correctCount) {
        String status;
        if (solvedCount == 0) {
            status = "UNTRIED";
        } else if (correctCount * 100 >= solvedCount * 70) {
            status = "MASTERED";
        } else {
            status = "WEAK";
        }
        return new ConceptNodeResponse(
                conceptId, name, semester, description, chapter,
                depth, parentConceptId, solvedCount, correctCount, status
        );
    }
}