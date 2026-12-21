package com.ssafy.resolve.domain.admin.controller;

import com.ssafy.resolve.domain.admin.dto.AdminChallengeDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeSummaryResponse;
import com.ssafy.resolve.domain.admin.service.AdminChallengeService;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.auth.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "관리자 - 챌린지", description = "챌린지 목록 · 공식 개설 · 강제 종료 · 삭제 (F1320)")
@RestController
@RequestMapping("/api/admin/challenges")
@RequiredArgsConstructor
public class AdminChallengeController {

    private final AdminChallengeService adminChallengeService;

    @Operation(summary = "챌린지 목록", description = "F1320 · 최신 개설순. 참여자 수(참여 취소 제외) · 완주율 포함")
    @GetMapping
    public ApiResponse<PageResponse<AdminChallengeSummaryResponse>> getChallenges(
            @Parameter(description = "ongoing | upcoming | ended, 생략: 전체") @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean official,
            @Parameter(description = "제목 · 개설자 닉네임") @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(adminChallengeService.getChallenges(status, official, keyword, page, size));
    }

    @Operation(summary = "챌린지 상세", description = "F1320")
    @GetMapping("/{challengeId}")
    public ApiResponse<AdminChallengeDetailResponse> getChallenge(@PathVariable Long challengeId) {
        return ApiResponse.ok(adminChallengeService.getChallenge(challengeId));
    }

    @Operation(summary = "공식 챌린지 개설", description = "F1320 · 본문은 POST /api/challenges 와 같습니다. 개설 상한을 보지 않고, 관리자는 참여하지 않습니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> createChallenge(@LoginMember Long adminId,
                                                          @Valid @RequestBody ChallengeCreateRequest request) {
        Long challengeId = adminChallengeService.createOfficialChallenge(adminId, request);
        return ApiResponse.ok(Map.of("challengeId", challengeId), "공식 챌린지를 열었습니다.");
    }

    @Operation(summary = "강제 종료", description = "F1320 · 종료일을 어제로 당깁니다. 진행 중인 챌린지만 (오늘 시작한 챌린지는 409)")
    @PatchMapping("/{challengeId}/close")
    public ApiResponse<AdminChallengeDetailResponse> closeChallenge(@LoginMember Long adminId,
                                                                    @PathVariable Long challengeId) {
        return ApiResponse.ok(adminChallengeService.closeChallenge(adminId, challengeId), "챌린지를 종료했습니다.");
    }

    @Operation(summary = "강제 삭제", description = "F1320 · 다른 참여자의 기록이 있어도 지웁니다. 참여 · 진행 기록도 함께 지워집니다.")
    @DeleteMapping("/{challengeId}")
    public ApiResponse<Void> deleteChallenge(@LoginMember Long adminId, @PathVariable Long challengeId) {
        adminChallengeService.deleteChallenge(adminId, challengeId);
        return ApiResponse.ok(null, "챌린지를 삭제했습니다.");
    }
}
