package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자 신고 큐의 대상 1건 (F1324). 같은 대상의 신고를 묶어 보여 준다.
 * - reportCount: 조회한 상태(status)의 신고 수, reasonTypes: 그 신고들의 사유 종류
 * - boardId · boardTitle: 대상 글 (댓글이면 그 댓글이 달린 글)
 * - preview: 글 · 댓글 본문 앞부분 (원문 그대로, 최대 120자)
 * - targetDeleted: 대상이 삭제되어 남아 있지 않으면 true (이때 boardId · preview · writer 는 null)
 */
public record AdminReportSummaryResponse(
        String targetType,
        Long targetId,
        Long boardId,
        String boardTitle,
        String preview,
        WriterResponse writer,
        boolean targetHidden,
        boolean targetDeleted,
        long reportCount,
        List<String> reasonTypes,
        LocalDateTime firstReportedAt,
        LocalDateTime lastReportedAt,
        LocalDateTime handledAt
) {
}
