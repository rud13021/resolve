package com.ssafy.resolve.domain.board.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 게시글 작성 · 수정 요청 (F1314). 수정 시에도 모든 필드를 보낸다.
 * problemId 는 선택이며, 수정 시 null 로 보내면 문제 태그가 해제된다.
 */
public record BoardRequest(
        @NotNull(message = "게시판 유형(QUESTION / SOLUTION / FREE)을 선택해 주세요.")
        BoardType boardType,

        Long problemId,

        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = 200, message = "제목은 200자 이하로 입력해 주세요.")
        String title,

        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 20000, message = "내용은 20,000자 이하로 입력해 주세요.")
        String content
) {
}
