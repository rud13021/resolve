package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import java.time.LocalDateTime;

/** 대상에 들어온 신고 1건 (F1324 상세). handledByNickname: 처리한 관리자 닉네임 (대기 중이면 null) */
public record AdminReportItem(
        Long reportId,
        WriterResponse reporter,
        String reasonType,
        String reasonDetail,
        String status,
        String handledByNickname,
        LocalDateTime handledAt,
        LocalDateTime createdAt
) {
}
