package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/** 날짜별 건수 (통계 매퍼 결과). 건수가 0 인 날은 쿼리 결과에 없으므로 서비스가 채운다. */
public record AdminDailyCount(LocalDate date, long count) {
}
