package com.ssafy.resolve.domain.admin.dto;

/** 영역(math_problems.category)별 풀이 집계 (F1332). correctRate 는 % (소수 첫째 자리) */
public record AdminCategoryAccuracy(
        String category,
        long attempts,
        long correct,
        double correctRate,
        long learners
) {
}
