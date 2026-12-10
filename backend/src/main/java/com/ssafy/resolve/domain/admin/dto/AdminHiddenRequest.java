package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotNull;

/** 게시글 · 댓글 숨김 / 숨김 해제 요청 (F1319). { "hidden": true } */
public record AdminHiddenRequest(
        @NotNull(message = "숨김 여부(hidden)를 입력해 주세요.")
        Boolean hidden
) {
}
