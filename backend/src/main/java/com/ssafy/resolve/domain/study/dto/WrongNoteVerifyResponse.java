package com.ssafy.resolve.domain.study.dto;

import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import java.util.List;

/**
 * 쌍둥이 극복 인증 결과. challengeUpdates: 쌍둥이 문제 제출 반영 + 극복 반영을 챌린지별로 합친 것 (없으면 빈 배열)
 */
public record WrongNoteVerifyResponse(
        Long wrongNoteDetailId,
        Long twinProblemId,
        Long twinDetailId,
        String submittedAnswer,
        String correctAnswer,
        boolean correct,
        boolean resolved,
        String solution,
        String message,
        List<ChallengeUpdateResponse> challengeUpdates
) {
}