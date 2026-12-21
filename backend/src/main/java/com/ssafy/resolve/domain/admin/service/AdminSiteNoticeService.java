package com.ssafy.resolve.domain.admin.service;

import static com.ssafy.resolve.domain.admin.service.AdminAuditService.detail;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeRequest;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeResponse;
import com.ssafy.resolve.domain.sitenotice.dto.SiteNotice;
import com.ssafy.resolve.domain.sitenotice.dto.SiteNoticeLevel;
import com.ssafy.resolve.domain.sitenotice.mapper.SiteNoticeMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 서비스 공지 배너 관리 (F1334). 문구는 일반 텍스트로 저장하고 화면도 텍스트로 그린다.
 * 기간: 끝나는 시각은 시작보다 뒤 · 지금보다 뒤, 길이는 90일까지.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminSiteNoticeService {

    static final int MAX_PAGE_SIZE = 100;
    static final Duration MAX_PERIOD = Duration.ofDays(90);
    static final Set<String> PHASES = Set.of("ACTIVE", "SCHEDULED", "ENDED");

    private final SiteNoticeMapper siteNoticeMapper;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** phase: ACTIVE / SCHEDULED / ENDED / 생략. 그 밖의 값은 400 (field = phase) */
    public PageResponse<AdminSiteNoticeResponse> getNotices(String phase, int page, int size) {
        String safePhase = null;
        if (StringUtils.hasText(phase)) {
            safePhase = phase.trim().toUpperCase();
            if (!PHASES.contains(safePhase)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "상태를 다시 골라 주세요.", "phase");
            }
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDateTime now = now();
        List<AdminSiteNoticeResponse> content = siteNoticeMapper
                .findAll(safePhase, now, safeSize, safePage * safeSize).stream()
                .map(n -> AdminSiteNoticeResponse.of(n, now))
                .toList();
        return PageResponse.of(content, safePage, safeSize, siteNoticeMapper.countAll(safePhase, now));
    }

    @Transactional
    public AdminSiteNoticeResponse createNotice(Long adminId, AdminSiteNoticeRequest request) {
        SiteNotice notice = validated(request);
        notice.setCreatedBy(adminId);
        siteNoticeMapper.insert(notice);
        adminAuditService.record(adminId, AdminActionType.SITE_NOTICE_CREATE, notice.getNoticeId(),
                detail("message", AdminAuditService.shorten(notice.getMessage()),
                        "startsAt", notice.getStartsAt().toString(), "endsAt", notice.getEndsAt().toString()));
        return AdminSiteNoticeResponse.of(siteNoticeMapper.findById(notice.getNoticeId()), now());
    }

    @Transactional
    public AdminSiteNoticeResponse updateNotice(Long adminId, Long noticeId, AdminSiteNoticeRequest request) {
        SiteNotice before = findOrThrow(noticeId);
        SiteNotice notice = validated(request);
        notice.setNoticeId(noticeId);
        notice.setUpdatedBy(adminId);

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(before.getMessage(), notice.getMessage())) changed.add("message");
        if (!Objects.equals(before.getLevel(), notice.getLevel())) changed.add("level");
        if (!Objects.equals(before.getStartsAt(), notice.getStartsAt())) changed.add("startsAt");
        if (!Objects.equals(before.getEndsAt(), notice.getEndsAt())) changed.add("endsAt");
        if (changed.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "바꿀 내용이 없습니다.");
        }
        siteNoticeMapper.update(notice);
        adminAuditService.record(adminId, AdminActionType.SITE_NOTICE_UPDATE, noticeId,
                detail("message", AdminAuditService.shorten(notice.getMessage()), "changedFields", changed));
        return AdminSiteNoticeResponse.of(siteNoticeMapper.findById(noticeId), now());
    }

    @Transactional
    public void deleteNotice(Long adminId, Long noticeId) {
        SiteNotice notice = findOrThrow(noticeId);
        siteNoticeMapper.delete(noticeId);
        adminAuditService.record(adminId, AdminActionType.SITE_NOTICE_DELETE, noticeId,
                detail("message", AdminAuditService.shorten(notice.getMessage())));
    }

    private SiteNotice findOrThrow(Long noticeId) {
        SiteNotice notice = siteNoticeMapper.findById(noticeId);
        if (notice == null) {
            throw new BusinessException(ErrorCode.SITE_NOTICE_NOT_FOUND);
        }
        return notice;
    }

    private SiteNotice validated(AdminSiteNoticeRequest request) {
        String message = request.message().trim();
        SiteNoticeLevel level = SiteNoticeLevel.INFO;
        if (StringUtils.hasText(request.level())) {
            try {
                level = SiteNoticeLevel.valueOf(request.level().trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "배너 종류는 INFO · WARNING 중에서 골라 주세요.", "level");
            }
        }
        LocalDateTime now = now();
        LocalDateTime startsAt = (request.startsAt() == null ? now : request.startsAt()).truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime endsAt = request.endsAt().truncatedTo(ChronoUnit.MINUTES);
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "끝나는 시각은 시작 시각보다 뒤여야 해요.", "endsAt");
        }
        if (!endsAt.isAfter(now)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "끝나는 시각이 이미 지났어요.", "endsAt");
        }
        if (Duration.between(startsAt, endsAt).compareTo(MAX_PERIOD) > 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "배너 기간은 90일까지 정할 수 있어요.", "endsAt");
        }
        return SiteNotice.builder()
                .message(message)
                .level(level.name())
                .startsAt(startsAt)
                .endsAt(endsAt)
                .build();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
