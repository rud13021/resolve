package com.ssafy.resolve.domain.member.dto;

import com.ssafy.resolve.global.validation.ValidPassword;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 내 정보 수정 (F1308). 보낸 필드만 수정하고, null 인 필드는 기존 값을 유지한다.
 * 비밀번호를 바꾸려면 currentPassword 와 newPassword 를 함께 보낸다. (newPassword 가 null 이 아니면 변경을 시도한다)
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

        @ValidPassword
        String newPassword
) {
}
