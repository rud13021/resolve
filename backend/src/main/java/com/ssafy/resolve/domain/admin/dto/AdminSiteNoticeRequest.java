package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** 공지 배너 작성 · 수정. level 생략 = INFO, startsAt 생략 = 지금 */
public record AdminSiteNoticeRequest(
        @NotBlank(message = "배너 문구를 입력해 주세요.")
        @Size(max = 200, message = "배너 문구는 200자 이하로 입력해 주세요.")
        String message,

        String level,

        LocalDateTime startsAt,

        @NotNull(message = "끝나는 시각을 입력해 주세요.")
        LocalDateTime endsAt
) {
}
