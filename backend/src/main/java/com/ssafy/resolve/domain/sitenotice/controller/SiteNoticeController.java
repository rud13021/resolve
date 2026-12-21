package com.ssafy.resolve.domain.sitenotice.controller;

import com.ssafy.resolve.domain.sitenotice.dto.SiteNoticeResponse;
import com.ssafy.resolve.domain.sitenotice.service.SiteNoticeService;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "서비스 공지", description = "일반 화면 상단 공지 배너 (F1334)")
@RestController
@RequiredArgsConstructor
public class SiteNoticeController {

    private final SiteNoticeService siteNoticeService;

    @Operation(summary = "노출 중인 공지 배너", description = "F1334 · 로그인 불필요. 지금 기간에 해당하는 공지를 최근 시작순으로 최대 3개")
    @GetMapping("/api/site-notice")
    public ApiResponse<List<SiteNoticeResponse>> getActiveNotices() {
        return ApiResponse.ok(siteNoticeService.getActiveNotices());
    }
}
