package com.ssafy.resolve.domain.admin.dto;

import java.util.List;

/**
 * 학습 통계 (F1332). 전체 풀이 기록(study_log_detail) 집계만 담는다. (개별 회원 풀이는 담지 않는다)
 * - minAttempts: 취약 개념에 넣을 최소 풀이 수, activeDays: activeLearners 를 셀 기간(일)
 */
public record AdminLearningStatsResponse(
        int minAttempts,
        int activeDays,
        List<AdminCategoryAccuracy> categories,
        List<AdminConceptAccuracy> weakConcepts,
        List<AdminLearnerGroup> learners
) {
}
