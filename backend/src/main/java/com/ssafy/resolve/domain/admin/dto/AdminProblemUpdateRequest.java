package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.Size;

/**
 * 문제 내용 수정 요청 (F1320). 바꾸는 칸만 보내고, 보내지 않은(null) 칸은 그대로 둔다.
 * - questionText · answer 는 비울 수 없다. solution 을 빈 문자열로 보내면 해설을 지운다.
 * - 객관식: choices 는 비울 수 없고, answer 는 ①~⑤ 중 하나. 주관식: choices 는 넣을 수 없다 (빈 문자열은 허용).
 * 다른 칸(학교급 · 개념 등)은 바꿀 수 없다.
 */
public record AdminProblemUpdateRequest(
        @Size(max = 30000, message = "문제 본문은 30,000자 이하로 입력해 주세요.")
        String questionText,

        @Size(max = 2000, message = "보기는 2,000자 이하로 입력해 주세요.")
        String choices,

        @Size(max = 255, message = "정답은 255자 이하로 입력해 주세요.")
        String answer,

        @Size(max = 20000, message = "해설은 20,000자 이하로 입력해 주세요.")
        String solution
) {
}
