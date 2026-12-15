package com.ssafy.resolve.domain.challenge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * 챌린지 개설 요청 (F1312). 명세 필드 7개 + 선택 필드 goalType · dailyMin · maxParticipants (생략해도 동작).
 * 유형별 목표 범위 · 기간 · 영역 같은 규칙은 ChallengeService 에서 검증한다. (설계 §4-3)
 */
public record ChallengeCreateRequest(
        @NotBlank(message = "챌린지 이름을 입력해 주세요.")
        @Size(max = 60, message = "챌린지 이름은 60자 이하로 입력해 주세요.")
        String title,

        @Size(max = 2000, message = "설명은 2,000자 이하로 입력해 주세요.")
        String description,

        /** 생략 · 빈 값 · '전체' 는 전체 영역 */
        String category,

        @NotNull(message = "목표 수치를 입력해 주세요.")
        Integer targetCount,

        @Size(max = 500, message = "이미지 주소는 500자 이하로 입력해 주세요.")
        String imageUrl,

        @NotNull(message = "시작일을 입력해 주세요.")
        LocalDate startDate,

        @NotNull(message = "종료일을 입력해 주세요.")
        LocalDate endDate,

        /** SOLVE_COUNT / CORRECT_COUNT / STUDY_DAYS / WRONG_RESOLVE / STREAK_SOLVE. 생략하면 SOLVE_COUNT */
        String goalType,

        /** STUDY_DAYS · STREAK_SOLVE 만: 하루 인정 기준 (서로 다른 문제 수). 생략하면 1 */
        Integer dailyMin,

        /** 정원. 생략하면 제한 없음 */
        Integer maxParticipants
) {
}
