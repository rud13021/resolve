package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminBannedWordRequest;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeRequest;
import com.ssafy.resolve.domain.admin.dto.AdminSiteNoticeResponse;
import com.ssafy.resolve.domain.admin.dto.AdminSystemHealthResponse;
import com.ssafy.resolve.domain.admin.service.AdminBannedWordService;
import com.ssafy.resolve.domain.admin.service.AdminSiteNoticeService;
import com.ssafy.resolve.domain.admin.service.AdminSystemService;
import com.ssafy.resolve.domain.moderation.dto.BannedWord;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.auth.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 운영 도구", description = "공지 배너 (F1334) · 금칙어 (F1335) · 시스템 상태 (F1336)")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOperationController {

    private final AdminSiteNoticeService adminSiteNoticeService;
    private final AdminBannedWordService adminBannedWordService;
    private final AdminSystemService adminSystemService;

    @Operation(summary = "공지 배너 목록", description = "F1334 · 시작 시각 최신순")
    @GetMapping("/site-notices")
    public ApiResponse<PageResponse<AdminSiteNoticeResponse>> getNotices(
            @Parameter(description = "ACTIVE | SCHEDULED | ENDED, 생략: 전체") @RequestParam(required = false) String phase,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminSiteNoticeService.getNotices(phase, page, size));
    }

    @Operation(summary = "공지 배너 작성", description = "F1334 · startsAt 생략 = 지금, level 생략 = INFO, 기간 90일까지")
    @PostMapping("/site-notices")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminSiteNoticeResponse> createNotice(@LoginMember Long adminId,
                                                             @Valid @RequestBody AdminSiteNoticeRequest request) {
        return ApiResponse.ok(adminSiteNoticeService.createNotice(adminId, request), "공지 배너를 등록했습니다.");
    }

    @Operation(summary = "공지 배너 수정", description = "F1334")
    @PutMapping("/site-notices/{noticeId}")
    public ApiResponse<AdminSiteNoticeResponse> updateNotice(@LoginMember Long adminId, @PathVariable Long noticeId,
                                                             @Valid @RequestBody AdminSiteNoticeRequest request) {
        return ApiResponse.ok(adminSiteNoticeService.updateNotice(adminId, noticeId, request), "공지 배너를 수정했습니다.");
    }

    @Operation(summary = "공지 배너 삭제", description = "F1334")
    @DeleteMapping("/site-notices/{noticeId}")
    public ApiResponse<Void> deleteNotice(@LoginMember Long adminId, @PathVariable Long noticeId) {
        adminSiteNoticeService.deleteNotice(adminId, noticeId);
        return ApiResponse.ok(null, "공지 배너를 삭제했습니다.");
    }

    @Operation(summary = "금칙어 목록", description = "F1335 · 최근 등록순")
    @GetMapping("/banned-words")
    public ApiResponse<PageResponse<BannedWord>> getWords(@RequestParam(required = false) String keyword,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "50") int size) {
        return ApiResponse.ok(adminBannedWordService.getWords(keyword, page, size));
    }

    @Operation(summary = "금칙어 등록", description = "F1335 · 2 ~ 50자, 대소문자 · 공백만 다른 같은 단어는 409")
    @PostMapping("/banned-words")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BannedWord> addWord(@LoginMember Long adminId, @Valid @RequestBody AdminBannedWordRequest request) {
        return ApiResponse.ok(adminBannedWordService.addWord(adminId, request), "금칙어를 등록했습니다.");
    }

    @Operation(summary = "금칙어 수정", description = "F1335")
    @PutMapping("/banned-words/{wordId}")
    public ApiResponse<BannedWord> updateWord(@LoginMember Long adminId, @PathVariable Long wordId,
                                              @Valid @RequestBody AdminBannedWordRequest request) {
        return ApiResponse.ok(adminBannedWordService.updateWord(adminId, wordId, request), "금칙어를 수정했습니다.");
    }

    @Operation(summary = "금칙어 삭제", description = "F1335")
    @DeleteMapping("/banned-words/{wordId}")
    public ApiResponse<Void> deleteWord(@LoginMember Long adminId, @PathVariable Long wordId) {
        adminBannedWordService.deleteWord(adminId, wordId);
        return ApiResponse.ok(null, "금칙어를 삭제했습니다.");
    }

    @Operation(summary = "시스템 상태", description = "F1336 · Spring Boot 서버 · DB 연결 · AI 서버(/health, 제한 2초)")
    @GetMapping("/system/health")
    public ApiResponse<AdminSystemHealthResponse> getHealth() {
        return ApiResponse.ok(adminSystemService.getHealth());
    }
}
