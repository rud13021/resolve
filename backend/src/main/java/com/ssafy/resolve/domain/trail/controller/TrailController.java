package com.ssafy.resolve.domain.trail.controller;

import com.ssafy.resolve.domain.trail.dto.TrailDetailResponse;
import com.ssafy.resolve.domain.trail.dto.TrailNodeDetailResponse;
import com.ssafy.resolve.domain.trail.dto.TrailSummaryResponse;
import com.ssafy.resolve.domain.trail.service.TrailService;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "개념 트레일", description = "코드트리식 영역별 단계별 수학 개념 로드맵 & 노드 정복")
@RestController
@RequestMapping("/api/trails")
@RequiredArgsConstructor
public class TrailController {

    private final TrailService trailService;

    @Operation(summary = "영역별 개념 트레일 목록",
            description = "수학 영역별 개념 트레일, 내 정복률, 추천 여부, 다음 도전 개념을 조회합니다.")
    @GetMapping
    public ApiResponse<List<TrailSummaryResponse>> getTrails(
            @LoginMember Long memberId,
            @RequestParam(required = false) String school) {
        return ApiResponse.ok(trailService.getTrails(memberId, school));
    }

    @Operation(summary = "특정 영역 개념 트레일 로드맵 상세",
            description = "선택한 영역의 개념들을 학년·학기순 단계(stepOrder)로 정렬해 숙련도 상태와 함께 반환합니다.")
    @GetMapping("/{category}")
    public ApiResponse<TrailDetailResponse> getTrailDetail(
            @LoginMember Long memberId,
            @PathVariable String category,
            @RequestParam(required = false) String school) {
        return ApiResponse.ok(trailService.getTrailDetail(memberId, category, school));
    }

    @Operation(summary = "트레일 개념 노드 상세 & 단계별 연습 문제",
            description = "개념 설명, 직계 선수/후속 개념, 난이도(하→중→상)순 연습 문제와 내 풀이 완료 여부를 반환합니다.")
    @GetMapping("/nodes/{conceptId}")
    public ApiResponse<TrailNodeDetailResponse> getTrailNodeDetail(
            @LoginMember Long memberId,
            @PathVariable Integer conceptId,
            @RequestParam(required = false) String school) {
        return ApiResponse.ok(trailService.getTrailNodeDetail(memberId, conceptId, school));
    }
    
    @Operation(summary = "특정 영역 개념 트레일 로드맵 상세 (쿼리 파라미터 방식)",
            description = "영역명에 '/'가 포함된 경우에도 안전하게 로드맵을 조회합니다.")
    @GetMapping("/detail")
    public ApiResponse<TrailDetailResponse> getTrailDetailByQuery(
            @LoginMember Long memberId,
            @RequestParam String category,
            @RequestParam(required = false) String school) {
        return ApiResponse.ok(trailService.getTrailDetail(memberId, category, school));
    }
}