package com.ssafy.resolve.domain.admin.dto;

import java.util.List;

/**
 * 관리자 대시보드 요약 (F1321). 집계 값만 담는다. (개별 회원의 풀이 · AI 코칭 내용은 담지 않는다)
 * - totalMembers 는 탈퇴 회원 포함 전체, activeMembers · suspendedMembers 는 그 상태인 회원 수
 * - today* 는 서버 기준(Asia/Seoul) 오늘 값, daily 는 오늘을 포함한 최근 days 일 (오래된 날짜 먼저)
 * - hiddenBoards · hiddenComments 는 "오늘의 할 일" 카드용 현재 숨김 건수
 * - pendingReports 는 대기 중 신고가 있는 글 · 댓글 수 (대상 단위), pendingProblemReports 는 대기 중 문제 오류 신고 수
 * - todayAiFailures 는 오늘 실패한 AI 서버 호출 수 (ai_call_log)
 */
public record AdminStatsSummaryResponse(
        long totalMembers,
        long activeMembers,
        long suspendedMembers,
        long todayNewMembers,
        long todaySolvedCount,
        long todayAiCalls,
        long hiddenBoards,
        long hiddenComments,
        long pendingReports,
        long pendingProblemReports,
        long todayAiFailures,
        List<AdminDailyStat> daily
) {
}
