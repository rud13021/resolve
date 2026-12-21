package com.ssafy.resolve.domain.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 시스템 상태 (대시보드 하단). components 순서: SERVER, DATABASE, AI_SERVER */
public record AdminSystemHealthResponse(
        LocalDateTime checkedAt,
        LocalDateTime serverStartedAt,
        long uptimeSeconds,
        List<AdminHealthComponent> components
) {
}
