package com.ssafy.resolve.domain.challenge.controller;

import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.dto.ChallengeDetailResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSummaryResponse;
import com.ssafy.resolve.domain.challenge.service.ChallengeService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학습 습관 챌린지", description = "챌린지 개설 · 목록 · 상세 · 삭제 · 참여 · 진행도 · 취소 (F1312 ~ F1313)")
@RestController
@RequestMapping("/api/challenges")
@RequiredArgsConstructor
public class ChallengeController {

    private final ChallengeService challengeService;

    @Operation(summary = "챌린지 개설",
            description = "F1312 · 개설자는 자동으로 참여합니다. goalType(생략 시 SOLVE_COUNT) · dailyMin(STUDY_DAYS) · "
                    + "maxParticipants(생략 시 제한 없음)는 선택입니다. 생성된 challengeId 를 반환합니다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Map<String, Long>> createChallenge(@LoginMember Long memberId,
                                                          @Valid @RequestBody ChallengeCreateRequest request) {
        Long challengeId = challengeService.createChallenge(memberId, request);
        return ApiResponse.ok(Map.of("challengeId", challengeId), "챌린지를 열었어요.");
    }

    @Operation(summary = "챌린지 목록",
            description = "F1312 · 공식 챌린지가 먼저 나옵니다. page 는 0부터 시작합니다. "
                    + "joined=true · myStatus 는 로그인이 필요합니다(아니면 401).")
    @GetMapping
    public ApiResponse<PageResponse<ChallengeSummaryResponse>> getChallenges(
            @Parameter(description = "ongoing | upcoming | ended (생략 시 전체)") @RequestParam(required = false) String status,
            @Parameter(description = "대상 영역 (전체 또는 문제 영역)") @RequestParam(required = false) String category,
            @Parameter(description = "SOLVE_COUNT | CORRECT_COUNT | STUDY_DAYS | WRONG_RESOLVE")
            @RequestParam(required = false) String goalType,
            @Parameter(description = "true: 내가 참여한 챌린지만 (로그인 필요)")
            @RequestParam(defaultValue = "false") boolean joined,
            @Parameter(description = "내 참여 상태 IN_PROGRESS | COMPLETED | DROPPED (로그인 필요)")
            @RequestParam(required = false) String myStatus,
            @LoginMember(required = false) Long loginMemberId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(challengeService.getChallenges(
                status, category, goalType, joined, myStatus, loginMemberId, page, size));
    }

    @Operation(summary = "챌린지 상세", description = "F1312 · 참여자 랭킹(상위 50명) · 달성률과 내 참여 정보를 함께 반환합니다.")
    @GetMapping("/{challengeId}")
    public ApiResponse<ChallengeDetailResponse> getChallenge(@PathVariable Long challengeId,
                                                             @LoginMember(required = false) Long loginMemberId) {
        return ApiResponse.ok(challengeService.getChallenge(challengeId, loginMemberId));
    }
}
