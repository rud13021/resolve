package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeRequest;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeResponse;
import com.ssafy.resolve.domain.sitenotice.dto.SiteNotice;
import com.ssafy.resolve.domain.sitenotice.mapper.SiteNoticeMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdminSiteNoticeServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 9, 30, 15);
    private static final Long ADMIN = 1L;

    private SiteNoticeMapper mapper;
    private AdminAuditService audit;
    private AdminSiteNoticeService service;

    @BeforeEach
    void setUp() {
        mapper = mock(SiteNoticeMapper.class);
        audit = mock(AdminAuditService.class);
        service = new AdminSiteNoticeService(mapper, audit, Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
    }

    private static SiteNotice notice(Long id, LocalDateTime start, LocalDateTime end) {
        return SiteNotice.builder().noticeId(id).message("점검 안내").level("INFO").startsAt(start).endsAt(end)
                .createdBy(ADMIN).build();
    }

    private String fieldOf(AdminSiteNoticeRequest request) {
        try {
            service.createNotice(ADMIN, request);
        } catch (BusinessException e) {
            return e.getField();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    @Test
    void 작성은_시작_생략이면_지금_분_단위_종류_생략이면_INFO_로_저장하고_로그를_남긴다() {
        doAnswer(inv -> {
            ((SiteNotice) inv.getArgument(0)).setNoticeId(7L);
            return null;
        }).when(mapper).insert(any());
        when(mapper.findById(7L)).thenReturn(notice(7L, NOW.withSecond(0), NOW.plusDays(1)));

        AdminSiteNoticeResponse result = service.createNotice(ADMIN,
                new AdminSiteNoticeRequest("  점검 안내 ", null, null, NOW.plusDays(1)));

        ArgumentCaptor<SiteNotice> captor = ArgumentCaptor.forClass(SiteNotice.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getMessage()).isEqualTo("점검 안내");
        assertThat(captor.getValue().getLevel()).isEqualTo("INFO");
        assertThat(captor.getValue().getStartsAt()).isEqualTo(NOW.withSecond(0));
        assertThat(captor.getValue().getCreatedBy()).isEqualTo(ADMIN);
        assertThat(result.phase()).isEqualTo("ACTIVE");
        verify(audit).record(eq(ADMIN), eq(AdminActionType.SITE_NOTICE_CREATE), eq(7L), any());
    }

    @Test
    void 종류_기간이_잘못되면_400_이고_저장하지_않는다() {
        assertThat(fieldOf(new AdminSiteNoticeRequest("문구", "DANGER", null, NOW.plusDays(1)))).isEqualTo("level");
        assertThat(fieldOf(new AdminSiteNoticeRequest("문구", null, NOW.plusDays(2), NOW.plusDays(1))))
                .isEqualTo("endsAt");
        assertThat(fieldOf(new AdminSiteNoticeRequest("문구", null, NOW.minusDays(2), NOW.minusDays(1))))
                .isEqualTo("endsAt");
        assertThat(fieldOf(new AdminSiteNoticeRequest("문구", null, NOW, NOW.plusDays(91)))).isEqualTo("endsAt");
        verify(mapper, never()).insert(any());
    }

    @Test
    void 수정은_바뀐_칸을_로그에_남기고_바뀐_것이_없으면_400_없으면_404() {
        SiteNotice before = notice(3L, NOW.withSecond(0), NOW.plusDays(1).withSecond(0));
        when(mapper.findById(3L)).thenReturn(before);
        AdminSiteNoticeRequest same = new AdminSiteNoticeRequest("점검 안내", "INFO", before.getStartsAt(),
                before.getEndsAt());
        assertThatThrownBy(() -> service.updateNotice(ADMIN, 3L, same)).isInstanceOf(BusinessException.class);

        service.updateNotice(ADMIN, 3L, new AdminSiteNoticeRequest("점검 안내", "WARNING", before.getStartsAt(),
                before.getEndsAt()));
        verify(mapper).update(org.mockito.ArgumentMatchers.argThat(n -> n.getNoticeId().equals(3L)
                && n.getLevel().equals("WARNING") && n.getUpdatedBy().equals(ADMIN)));
        verify(audit).record(ADMIN, AdminActionType.SITE_NOTICE_UPDATE, 3L,
                AdminAuditService.detail("message", "점검 안내", "changedFields", List.of("level")));

        assertThatThrownBy(() -> service.updateNotice(ADMIN, 9L, same))
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(ErrorCode.SITE_NOTICE_NOT_FOUND));
    }

    @Test
    void 삭제는_없으면_404_있으면_지우고_로그() {
        assertThatThrownBy(() -> service.deleteNotice(ADMIN, 9L)).isInstanceOf(BusinessException.class);
        verify(mapper, never()).delete(anyLong());

        when(mapper.findById(3L)).thenReturn(notice(3L, NOW, NOW.plusDays(1)));
        service.deleteNotice(ADMIN, 3L);
        verify(mapper).delete(3L);
        verify(audit).record(eq(ADMIN), eq(AdminActionType.SITE_NOTICE_DELETE), eq(3L), any());
    }

    @Test
    void 목록은_상태를_계산하고_잘못된_상태_값은_400() {
        when(mapper.findAll(null, NOW, 20, 0)).thenReturn(List.of(
                notice(1L, NOW.plusHours(1), NOW.plusDays(1)),
                notice(2L, NOW.minusDays(2), NOW.minusDays(1))));
        assertThat(service.getNotices(null, 0, 20).content()).extracting(AdminSiteNoticeResponse::phase)
                .containsExactly("SCHEDULED", "ENDED");
        assertThatThrownBy(() -> service.getNotices("live", 0, 20))
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("phase"));
    }
}
