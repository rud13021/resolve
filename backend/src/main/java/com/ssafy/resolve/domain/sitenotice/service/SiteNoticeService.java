package com.ssafy.resolve.domain.sitenotice.service;

import com.ssafy.resolve.domain.sitenotice.dto.SiteNoticeResponse;
import com.ssafy.resolve.domain.sitenotice.mapper.SiteNoticeMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공개: 지금 노출 중인 서비스 공지 배너 (F1334). 관리 기능은 AdminSiteNoticeService */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SiteNoticeService {

    /** 한 번에 보여 줄 배너 수 (최근 시작순) */
    static final int ACTIVE_LIMIT = 3;

    private final SiteNoticeMapper siteNoticeMapper;
    private final Clock clock;

    public List<SiteNoticeResponse> getActiveNotices() {
        return siteNoticeMapper.findActive(LocalDateTime.now(clock), ACTIVE_LIMIT).stream()
                .map(SiteNoticeResponse::from)
                .toList();
    }
}
