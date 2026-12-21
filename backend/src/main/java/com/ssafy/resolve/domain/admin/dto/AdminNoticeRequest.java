package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotNull;

/** 게시글 공지 고정 / 해제 요청 (F1319). { "notice": true } */
public record AdminNoticeRequest(
        @NotNull(message = "공지 여부(notice)를 입력해 주세요.")
        Boolean notice
) {
}
