package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;

/**
 * 챌린지 목록 검색 조건 (MyBatis 파라미터).
 * phase: ongoing / upcoming / ended 를 enum 이름으로 (null 이면 전체), today 는 단계 판정 기준일(KST).
 * joinedMemberId: 이 회원이 참여한(상태 무관) 챌린지만. myStatus: 이 회원의 참여 저장 상태로 거른다.
 * viewerId: 내 진행(myParticipation) 표시용. 로그인하지 않았으면 null.
 */
public record ChallengeSearchCondition(
        String phase,
        LocalDate today,
        String category,
        String goalType,
        Long joinedMemberId,
        String myStatus,
        Long viewerId,
        int size,
        long offset
) {
}
