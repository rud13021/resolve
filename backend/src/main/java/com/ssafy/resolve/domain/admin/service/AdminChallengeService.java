package com.ssafy.resolve.domain.admin.service;

import static com.ssafy.resolve.domain.admin.service.AdminAuditService.detail;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeSummaryResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminChallengeMapper;
import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.dto.ChallengePhase;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.challenge.service.ChallengeService;
import com.ssafy.resolve.domain.challenge.service.ChallengeTime;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 관리자 챌린지 관리 (F1320): 목록(참여자 수 · 완주율) · 상세 · 공식 챌린지 개설 · 강제 종료 · 삭제.
 * 강제 종료는 종료일을 어제로 당긴다 (챌린지에 상태 칸이 없고, 끝남은 기간으로 판단하므로).
 * 이미 지급된 등급 · AI 크레딧 보상은 되돌리지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminChallengeService {

    static final int MAX_PAGE_SIZE = 100;

    private final AdminChallengeMapper adminChallengeMapper;
    private final ChallengeMapper challengeMapper;
    private final ChallengeService challengeService;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** status: ongoing / upcoming / ended / 생략. 그 밖의 값은 400 (field = status) */
    public PageResponse<AdminChallengeSummaryResponse> getChallenges(String status, Boolean official, String keyword,
                                                                     int page, int size) {
        ChallengePhase phase = null;
        if (StringUtils.hasText(status)) {
            phase = ChallengePhase.parse(status);
            if (phase == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "상태는 ongoing · upcoming · ended 중에서 골라 주세요.",
                        "status");
            }
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminChallengeSearchCondition condition = new AdminChallengeSearchCondition(
                phase == null ? null : phase.apiValue(),
                official,
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                ChallengeTime.today(clock),
                safeSize,
                safePage * safeSize);
        return PageResponse.of(adminChallengeMapper.findAll(condition), safePage, safeSize,
                adminChallengeMapper.countAll(condition));
    }

    public AdminChallengeDetailResponse getChallenge(Long challengeId) {
        Challenge challenge = challengeMapper.findById(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        return toDetail(challenge);
    }

    /** 공식 챌린지 개설. 검증은 일반 개설과 같고, 개설 · 참여 상한은 보지 않으며 관리자는 참여하지 않는다. */
    @Transactional
    public Long createOfficialChallenge(Long adminId, ChallengeCreateRequest request) {
        Long challengeId = challengeService.createOfficialChallenge(adminId, request);
        adminAuditService.record(adminId, AdminActionType.CHALLENGE_CREATE, challengeId,
                detail("title", request.title().trim()));
        return challengeId;
    }

    /**
     * 강제 종료: 종료일을 어제로 당긴다. 진행 중이던 참여자는 그 시점 진행도로 끝나고(완주 못 하면 FAILED 표시),
     * 오늘 이후의 풀이는 세지 않는다. 이미 끝났으면 409 CHALLENGE_ENDED,
     * 시작 전이거나 오늘 시작했으면 (어제로 당기면 시작일보다 앞서므로) 409 CHALLENGE_CLOSE_NOT_ALLOWED
     */
    @Transactional
    public AdminChallengeDetailResponse closeChallenge(Long adminId, Long challengeId) {
        Challenge challenge = lockOrThrow(challengeId);
        LocalDate today = ChallengeTime.today(clock);
        if (challenge.getEndDate().isBefore(today)) {
            throw new BusinessException(ErrorCode.CHALLENGE_ENDED);
        }
        if (!challenge.getStartDate().isBefore(today)) {
            throw new BusinessException(ErrorCode.CHALLENGE_CLOSE_NOT_ALLOWED);
        }
        LocalDate newEnd = today.minusDays(1);
        AdminChallengeSummaryResponse before = adminChallengeMapper.findSummaryById(challengeId, today);
        adminChallengeMapper.updateEndDate(challengeId, newEnd);
        adminAuditService.record(adminId, AdminActionType.CHALLENGE_CLOSE, challengeId, detail(
                "title", challenge.getTitle(),
                "official", challenge.isOfficial(),
                "previousEndDate", challenge.getEndDate().toString(),
                "endDate", newEnd.toString(),
                "inProgress", before.inProgressCount()));
        challenge.setEndDate(newEnd);
        return toDetail(challenge);
    }

    /** 강제 삭제: 다른 참여자의 기록이 있어도 지운다 (참여 · 진행 · 등급 기록은 FK CASCADE). */
    @Transactional
    public void deleteChallenge(Long adminId, Long challengeId) {
        Challenge challenge = lockOrThrow(challengeId);
        AdminChallengeSummaryResponse summary =
                adminChallengeMapper.findSummaryById(challengeId, ChallengeTime.today(clock));
        challengeMapper.deleteChallenge(challengeId);
        adminAuditService.record(adminId, AdminActionType.CHALLENGE_DELETE, challengeId, detail(
                "title", challenge.getTitle(),
                "creatorId", challenge.getCreatorId(),
                "official", challenge.isOfficial(),
                "participants", summary.participantCount() + summary.droppedCount(),
                "completed", summary.completedCount()));
    }

    private Challenge lockOrThrow(Long challengeId) {
        Challenge challenge = challengeMapper.lockForUpdate(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        return challenge;
    }

    private AdminChallengeDetailResponse toDetail(Challenge challenge) {
        AdminChallengeSummaryResponse summary =
                adminChallengeMapper.findSummaryById(challenge.getChallengeId(), ChallengeTime.today(clock));
        return new AdminChallengeDetailResponse(summary, challenge.getDescription(), challenge.getDailyMin(),
                challenge.getMaxParticipants(), challenge.getImageUrl());
    }
}
