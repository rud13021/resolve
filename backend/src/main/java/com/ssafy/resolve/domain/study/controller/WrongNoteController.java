package com.ssafy.resolve.domain.study.controller;

import com.ssafy.resolve.domain.study.dto.WrongNoteClinicResponse;
import com.ssafy.resolve.domain.study.dto.WrongNoteItemResponse;
import com.ssafy.resolve.domain.study.dto.WrongNoteUpdateRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyResponse;
import com.ssafy.resolve.domain.study.service.WrongNoteService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "오답 클리닉", description = "오답노트 관리 및 Re:Solve 3단계 극복 폐루프(쌍둥이 졸업 인증)")
@RestController
@RequestMapping("/api/wrong-notes")
@RequiredArgsConstructor
public class WrongNoteController {

    private final WrongNoteService wrongNoteService;

    @Operation(summary = "내 오답노트 목록", description = "영역 · 오답 원인 · 극복 여부로 필터링합니다. 미극복 항목이 먼저 표시됩니다.")
    @GetMapping
    public ApiResponse<PageResponse<WrongNoteItemResponse>> getWrongNotes(
            @LoginMember Long memberId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String wrongReason,
            @RequestParam(required = false) Boolean resolved,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(wrongNoteService.getWrongNotes(
                memberId, category, wrongReason, resolved, page, size));
    }

    @Operation(summary = "오답 클리닉 처방전 상세",
            description = "오답 정보, 선수 개념 구멍 지도, 징검다리 문제, 쌍둥이 졸업 인증 문제를 한 번에 조회합니다.")
    @GetMapping("/{detailId}")
    public ApiResponse<WrongNoteClinicResponse> getWrongNoteClinic(
            @LoginMember Long memberId,
            @PathVariable Long detailId) {
        return ApiResponse.ok(wrongNoteService.getWrongNoteClinic(memberId, detailId));
    }

    @Operation(summary = "오답 원인 태그 · 메모 수정")
    @PatchMapping("/{detailId}")
    public ApiResponse<Void> updateWrongNote(
            @LoginMember Long memberId,
            @PathVariable Long detailId,
            @RequestBody WrongNoteUpdateRequest request) {
        wrongNoteService.updateWrongNote(memberId, detailId, request);
        return ApiResponse.ok(null, "오답노트가 수정되었습니다.");
    }

    @Operation(summary = "쌍둥이 문제 극복 졸업 인증",
            description = "동일 개념의 쌍둥이 문제를 맞히면 오답이 자동으로 '극복 완료' 처리됩니다.")
    @PostMapping("/{detailId}/verify")
    public ApiResponse<WrongNoteVerifyResponse> verifyWithTwin(
            @LoginMember Long memberId,
            @PathVariable Long detailId,
            @Valid @RequestBody WrongNoteVerifyRequest request) {
        WrongNoteVerifyResponse response = wrongNoteService.verifyWithTwin(memberId, detailId, request);
        return ApiResponse.ok(response, response.message());
    }

    @Operation(summary = "오답노트 해제", description = "풀이 이력은 유지하고 오답노트 목록에서만 제외합니다.")
    @DeleteMapping("/{detailId}")
    public ApiResponse<Void> removeWrongNote(
            @LoginMember Long memberId,
            @PathVariable Long detailId) {
        wrongNoteService.removeWrongNote(memberId, detailId);
        return ApiResponse.ok(null, "오답노트에서 해제되었습니다.");
    }
}