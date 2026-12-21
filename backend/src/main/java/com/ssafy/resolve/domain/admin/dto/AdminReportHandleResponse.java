package com.ssafy.resolve.domain.admin.dto;

/**
 * 신고 처리 결과 (F1324).
 * status: 처리한 신고의 새 상태(RESOLVED | REJECTED), handledCount: 처리한 신고 수
 * targetHidden: 처리 후 대상 숨김 여부 (삭제된 대상이면 false), writerSuspended: 이번 처리로 작성자를 정지했는지
 */
public record AdminReportHandleResponse(
        String targetType,
        Long targetId,
        String status,
        int handledCount,
        boolean targetHidden,
        boolean writerSuspended
) {
}
