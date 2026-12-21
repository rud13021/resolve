package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** 신고 큐 조회 결과 한 줄 (매퍼 전용). reasonTypes 는 GROUP_CONCAT 결과("ABUSE,SPAM") 그대로다. */
public record AdminReportRow(
        String targetType,
        Long targetId,
        Long boardId,
        String boardTitle,
        String preview,
        WriterResponse writer,
        boolean targetHidden,
        boolean targetDeleted,
        long reportCount,
        String reasonTypes,
        LocalDateTime firstReportedAt,
        LocalDateTime lastReportedAt,
        LocalDateTime handledAt
) {
    public AdminReportSummaryResponse toResponse() {
        List<String> reasons = reasonTypes == null || reasonTypes.isBlank()
                ? List.of()
                : Arrays.asList(reasonTypes.split(","));
        return new AdminReportSummaryResponse(targetType, targetId, boardId, boardTitle, preview, writer,
                targetHidden, targetDeleted, reportCount, reasons, firstReportedAt, lastReportedAt, handledAt);
    }
}
