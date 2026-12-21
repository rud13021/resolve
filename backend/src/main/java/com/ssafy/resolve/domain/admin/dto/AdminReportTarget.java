package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;

/**
 * 신고 대상의 현재 상태 (F1324 상세 · 처리).
 * 댓글이면 boardId · boardTitle 은 댓글이 달린 글, boardHidden 은 그 글의 숨김 여부다. 대상이 삭제됐으면 매퍼가 null 을 돌려준다.
 */
public record AdminReportTarget(
        Long boardId,
        String boardTitle,
        String content,
        WriterResponse writer,
        boolean hidden,
        boolean boardHidden
) {
}
