package com.ssafy.resolve.domain.study.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record StudyLogRequest(
        LocalDate studyDate,
        @Size(max = 150, message = "제목은 150자 이하로 입력해 주세요.") String title,
        String memo
) {
}