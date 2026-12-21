package com.ssafy.resolve.domain.moderation.dto;

import java.time.LocalDateTime;

/** banned_word 1행. createdByNickname 은 등록한 관리자 (지워졌으면 null) */
public record BannedWord(
        Long wordId,
        String word,
        Long createdBy,
        String createdByNickname,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
