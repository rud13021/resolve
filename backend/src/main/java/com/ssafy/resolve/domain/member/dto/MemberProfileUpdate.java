package com.ssafy.resolve.domain.member.dto;

import lombok.Builder;
import lombok.Getter;

/**
 * 내 정보 수정에서 프로필 · 학습 목표를 바꿀 때 매퍼에 넘기는 값 (MemberMapper.updateProfile).
 * 닉네임 · 학교급 · 일일 목표는 null 이면 바꾸지 않는다.
 * 학년 · 학습 목표는 지울 수 있는 선택 항목이라 "바꿀지"를 따로 둔다. gradeChanged 가 true 이고 grade 가 null 이면 NULL 로 지운다.
 */
@Getter
@Builder
public class MemberProfileUpdate {

    private final Long memberId;
    private final String nickname;
    private final String schoolLevel;
    private final Integer dailyGoalCount;

    private final boolean gradeChanged;
    private final String grade;

    private final boolean targetLevelChanged;
    private final String targetLevel;
}
