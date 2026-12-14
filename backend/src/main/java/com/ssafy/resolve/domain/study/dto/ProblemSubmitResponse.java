package com.ssafy.resolve.domain.study.dto;

import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import java.util.List;

/**
 * 문제 제출 결과. challengeUpdates: 이번 제출로 +1 된 챌린지 (없으면 빈 배열, 챌린지 F1313 연동으로 추가)
 */
public record ProblemSubmitResponse(
        Long detailId,
        Long logId,
        Long problemId,
        String submittedAnswer,
        String correctAnswer,
        boolean correct,
        boolean wrongNote,
        String solution,
        Integer conceptId,
        String conceptName,
        List<ChallengeUpdateResponse> challengeUpdates
) {
}