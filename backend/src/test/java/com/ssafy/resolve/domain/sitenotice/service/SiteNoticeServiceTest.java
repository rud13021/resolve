package com.ssafy.resolve.domain.sitenotice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.sitenotice.dto.SiteNotice;
import com.ssafy.resolve.domain.sitenotice.dto.SiteNoticeResponse;
import com.ssafy.resolve.domain.sitenotice.mapper.SiteNoticeMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class SiteNoticeServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 9, 30);

    @Test
    void 지금_시각으로_노출_중인_배너를_3개까지_돌려주고_관리자_정보는_뺀다() {
        SiteNoticeMapper mapper = mock(SiteNoticeMapper.class);
        SiteNoticeService service = new SiteNoticeService(mapper, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        when(mapper.findActive(NOW, 3)).thenReturn(List.of(SiteNotice.builder().noticeId(1L).message("점검 안내")
                .level("WARNING").startsAt(NOW.minusHours(1)).endsAt(NOW.plusHours(1)).createdBy(9L).build()));

        List<SiteNoticeResponse> result = service.getActiveNotices();

        assertThat(result).containsExactly(new SiteNoticeResponse(1L, "점검 안내", "WARNING",
                NOW.minusHours(1), NOW.plusHours(1)));
    }
}
