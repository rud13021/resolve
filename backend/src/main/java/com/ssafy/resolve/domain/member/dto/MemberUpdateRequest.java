package com.ssafy.resolve.domain.member.dto;

import com.ssafy.resolve.global.validation.ValidPassword;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 내 정보 수정 (F1308). 보낸 필드만 수정하고, null 인 필드는 기존 값을 유지한다.
 * 선택 항목인 grade · targetLevel 은 "" 또는 공백만 보내면 값을 지운다(NULL). 그 외 값은 앞뒤 공백을 빼고 저장한다.
 * 비밀번호를 바꾸려면 currentPassword 와 newPassword 를 함께 보낸다. (newPassword 가 null 이 아니면 변경을 시도한다)
 * newPassword 를 빈 값("", "   ")으로 보내거나, currentPassword 만 보내면 "새 비밀번호를 입력해 주세요." 로 400 응답한다.
 */
public record MemberUpdateRequest(
        @Size(min = 2, max = 20, message = "닉네임은 2~20자로 입력해 주세요.")
        String nickname,

        @Pattern(regexp = "^(중학교|고등학교|대학교)$", message = "학교급은 중학교 / 고등학교 / 대학교 중 하나여야 합니다.")
        String schoolLevel,

        @Size(max = 30, message = "학년은 30자 이하로 입력해 주세요.")
        String grade,

        @Size(max = 100, message = "학습 목표는 100자 이하로 입력해 주세요.")
        String targetLevel,

        @Min(value = 1, message = "일일 목표 문항 수는 1 이상이어야 합니다.")
        @Max(value = 100, message = "일일 목표 문항 수는 100 이하여야 합니다.")
        Integer dailyGoalCount,

        String currentPassword,

        // null 은 "변경하지 않음". 빈 값은 @ValidPassword 가 통과시키므로 여기서 거절한다. (@NotBlank 와 같은 공백 기준)
        @Pattern(regexp = "(?s).*[^\\x00-\\x20].*", message = "새 비밀번호를 입력해 주세요.")
        @ValidPassword
        String newPassword
) {
}
