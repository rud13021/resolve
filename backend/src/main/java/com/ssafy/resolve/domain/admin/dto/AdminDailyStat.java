package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDate;

/**
 * 대시보드 일별 추이 한 칸 (F1321). 데이터가 없는 날도 0 으로 채워 연속된 날짜로 내려간다.
 * aiCalls 는 저장된 AI 결과(ai_coaching_log + ai_weekly_report) 수다. (실패한 호출은 세지 않는다)
 */
public record AdminDailyStat(LocalDate date, long newMembers, long solvedCount, long boardCount, long aiCalls) {
}
