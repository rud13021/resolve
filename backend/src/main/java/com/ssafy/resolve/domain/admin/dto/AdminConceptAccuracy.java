package com.ssafy.resolve.domain.admin.dto;

/** 정답률이 낮은 개념 (F1332). attempts 가 최소 기준 이상인 개념만. correctRate 는 % */
public record AdminConceptAccuracy(
        Integer conceptId,
        String conceptName,
        String semester,
        long attempts,
        double correctRate,
        long learners
) {
}
