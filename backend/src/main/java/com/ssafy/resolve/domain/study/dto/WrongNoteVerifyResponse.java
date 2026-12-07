package com.ssafy.resolve.domain.study.dto;

public record WrongNoteVerifyResponse(
        Long wrongNoteDetailId,
        Long twinProblemId,
        Long twinDetailId,
        String submittedAnswer,
        String correctAnswer,
        boolean correct,
        boolean resolved,
        String solution,
        String message
) {
}