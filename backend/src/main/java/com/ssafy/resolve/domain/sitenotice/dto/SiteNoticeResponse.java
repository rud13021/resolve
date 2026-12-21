package com.ssafy.resolve.domain.sitenotice.dto;

import java.time.LocalDateTime;

/** 공개 API 응답: 지금 보여 줄 배너 */
public record SiteNoticeResponse(
        Long noticeId,
        String message,
        String level,
        LocalDateTime startsAt,
        LocalDateTime endsAt
) {
    public static SiteNoticeResponse from(SiteNotice notice) {
        return new SiteNoticeResponse(notice.getNoticeId(), notice.getMessage(), notice.getLevel(),
                notice.getStartsAt(), notice.getEndsAt());
    }
}
