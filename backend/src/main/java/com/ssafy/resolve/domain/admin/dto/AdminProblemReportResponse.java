package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;

/** 문제 오류 신고 1건 (F1326). problemActive: 지금 문제가 활성 상태인지, handledByNickname: 처리한 관리자 (대기 중이면 null) */
public record AdminProblemReportResponse(
        Long problemReportId,
        Long problemId,
        String problemCode,
        boolean problemActive,
        WriterResponse reporter,
        String reason,
        String status,
        String handledByNickname,
        LocalDateTime handledAt,
        LocalDateTime createdAt
) {
}
