package com.ssafy.resolve.domain.study.dto;

public record WrongNoteUpdateRequest(
        String wrongReason,
        String wrongMemo,
        Boolean resolved
) {
}