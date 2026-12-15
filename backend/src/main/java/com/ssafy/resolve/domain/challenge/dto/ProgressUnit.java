package com.ssafy.resolve.domain.challenge.dto;

import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 진행 원장에 넣을 인정 단위 1건 (재동기화 백필용) */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProgressUnit {
    private String unitKey;
    private LocalDate activityDate;
    private Long sourceDetailId;
}
