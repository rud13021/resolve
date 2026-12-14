package com.ssafy.resolve.domain.challenge.service.rule;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 목표 유형 하나의 규칙: "무엇을 셀지"만 정한다 (설계 §14-5).
 * 잠금 · 원장 INSERT IGNORE · 영향 행 판정 · 상한 · 완주 · 보상 훅은 ChallengeProgressService 공통 코드가 맡는다.
 * 새 유형 = 이 인터페이스 구현 1개 + GoalType 값 + 마이그레이션의 CHECK 갱신 + 프론트 GOAL_TYPES 1줄.
 */
public interface GoalRule {

    GoalType type();

    /** 이 사건이 이 유형의 진행도를 움직일 수 있는가 (대상 챌린지 잠금 범위를 정한다) */
    boolean listensTo(ProgressEvent event);

    /** 이 챌린지 원장에 넣을 단위 키. 인정 조건을 못 채웠으면 null */
    String unitOf(ProgressEvent event, Challenge challenge, ChallengeParticipant participant);

    /** 원장에 새 단위가 들어간 뒤의 진행 값 (상한 적용 전). 수량형은 현재 값 + 1 */
    int countAfterInsert(Challenge challenge, ChallengeParticipant participant);

    /** 재동기화: [from, to) 활동에서 빠졌을 수 있는 단위. 백필하지 않는 유형은 빈 목록 */
    List<ProgressUnit> resyncUnits(Challenge challenge, ChallengeParticipant participant,
                                   LocalDateTime from, LocalDateTime to);

    /** 원장으로 다시 잰 진행 값 (상한 적용 전). current_count = LEAST(measure, target) 불변식의 measure */
    int measure(Challenge challenge, ChallengeParticipant participant);
}
