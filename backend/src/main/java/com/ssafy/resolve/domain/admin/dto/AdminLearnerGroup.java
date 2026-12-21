package com.ssafy.resolve.domain.admin.dto;

/**
 * 학교급 · 학년별 회원 분포 (F1332). 일반 회원(ROLE_USER) 중 활성(ACTIVE) 회원만 센다.
 * activeLearners 는 그중 최근 30일 안에 문제를 하나라도 푼 회원 수. grade 가 비었으면 null
 */
public record AdminLearnerGroup(
        String schoolLevel,
        String grade,
        long members,
        long activeLearners
) {
}
