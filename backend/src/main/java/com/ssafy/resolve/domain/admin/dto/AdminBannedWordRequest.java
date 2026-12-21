package com.ssafy.resolve.domain.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminBannedWordRequest(
        @NotBlank(message = "금칙어를 입력해 주세요.")
        @Size(max = 50, message = "금칙어는 2 ~ 50자로 입력해 주세요.")
        String word
) {
}
