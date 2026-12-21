package com.ssafy.resolve.domain.admin.dto;

import com.ssafy.resolve.domain.sitenotice.dto.SiteNotice;
import java.time.LocalDateTime;

/** phase: ACTIVE(노출 중) / SCHEDULED(예약) / ENDED(끝남) */
public record AdminSiteNoticeResponse(
        Long noticeId,
        String message,
        String level,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        String phase,
        Long createdBy,
        String createdByNickname,
        Long updatedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static AdminSiteNoticeResponse of(SiteNotice n, LocalDateTime now) {
        String phase = n.getStartsAt().isAfter(now) ? "SCHEDULED" : n.getEndsAt().isAfter(now) ? "ACTIVE" : "ENDED";
        return new AdminSiteNoticeResponse(n.getNoticeId(), n.getMessage(), n.getLevel(), n.getStartsAt(),
                n.getEndsAt(), phase, n.getCreatedBy(), n.getCreatedByNickname(), n.getUpdatedBy(),
                n.getCreatedAt(), n.getUpdatedAt());
    }
}
