package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.util.List;

/**
 * 신고 대상 상세 (F1324). 대상 원문(숨긴 것도 그대로)과 들어온 신고 전체(최신순)를 보여 준다.
 * - content: 글이면 본문, 댓글이면 댓글 내용. targetDeleted 면 boardId · boardTitle · content · writer 는 null
 * - boardHidden: 댓글이 달린 글이 숨겨져 있으면 true (글 대상이면 targetHidden 과 같다)
 */
public record AdminReportDetailResponse(
        String targetType,
        Long targetId,
        Long boardId,
        String boardTitle,
        String content,
        WriterResponse writer,
        boolean targetHidden,
        boolean boardHidden,
        boolean targetDeleted,
        long pendingCount,
        List<AdminReportItem> reports
) {
}
