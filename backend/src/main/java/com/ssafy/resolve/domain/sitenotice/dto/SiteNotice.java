package com.ssafy.resolve.domain.sitenotice.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** site_notice 1행. createdByNickname 은 목록 · 상세 조회 때만 채운다 (관리자가 지워졌으면 null) */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SiteNotice {

    private Long noticeId;
    private String message;
    private String level;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private Long createdBy;
    private Long updatedBy;
    private String createdByNickname;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
