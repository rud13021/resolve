package com.ssafy.resolve.domain.challenge.service;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.dto.ChallengeDetailResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeJoinResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeLeaveResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengePhase;
import com.ssafy.resolve.domain.challenge.dto.ChallengeProgressResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeRow;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSearchCondition;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSummaryResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTier;
import com.ssafy.resolve.domain.challenge.dto.DisplayStatus;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.MyParticipationResponse;
import com.ssafy.resolve.domain.challenge.dto.ParticipantStatus;
import com.ssafy.resolve.domain.challenge.dto.RankingItemResponse;
import com.ssafy.resolve.domain.challenge.dto.RankingRow;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.challenge.service.rule.ChallengeStreak;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * F1312 ~ F1313 챌린지 개설 · 목록 · 상세 · 삭제 · 참여 · 취소 (설계 §4, §6).
 * 쓰기 경로의 잠금 순서는 challenge → challenge_participant → challenge_progress_log 로 모두 같다 (§5-5).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChallengeService {

    static final int MAX_PAGE_SIZE = 100;
    static final int RANKING_LIMIT = 50;
    /** 남용 방지 상한 (설계 §4-3, Q6) */
    static final int MAX_OPEN_CREATED = 3;
    static final int MAX_ACTIVE_JOINS = 10;
    static final int MAX_PERIOD_DAYS = 90;
    static final int MAX_START_AHEAD_DAYS = 30;
    static final int MIN_TITLE_LENGTH = 2;
    static final int MAX_DAILY_MIN = 20;
    static final int MIN_PARTICIPANTS = 2;
    static final int MAX_PARTICIPANTS = 500;
    private static final Pattern HTTP_URL = Pattern.compile("^https?://\\S+$", Pattern.CASE_INSENSITIVE);

    private final ChallengeMapper challengeMapper;
    private final ChallengeProgressService progressService;
    private final MemberService memberService;
    private final Clock clock;

    /** math_problems 의 실제 영역. 처음 쓸 때 한 번 읽어 둔다 (문제 은행은 운영 중 영역이 바뀌지 않는다). */
    private volatile Set<String> problemCategories;

    // ------------------------------------------------------------------ 개설

    /**
     * F1312 챌린지 개설 → 개설자는 자동으로 참여한다. 생성된 챌린지 ID 를 돌려준다.
     * 입력 검증(400) → 개설 상한 · 참여 상한(409) 순으로 판정한다.
     */
    @Transactional
    public Long createChallenge(Long memberId, ChallengeCreateRequest request) {
        memberService.getActiveMember(memberId);
        LocalDate today = ChallengeTime.today(clock);
        Challenge challenge = toValidChallenge(memberId, request, today, false);

        if (challengeMapper.countOpenCreatedBy(memberId, today) >= MAX_OPEN_CREATED) {
            throw new BusinessException(ErrorCode.CHALLENGE_CREATE_LIMIT_EXCEEDED);
        }
        if (challengeMapper.countActiveJoins(memberId, today) >= MAX_ACTIVE_JOINS) {
            throw new BusinessException(ErrorCode.CHALLENGE_JOIN_LIMIT_EXCEEDED);
        }

        challengeMapper.insertChallenge(challenge);
        LocalDateTime now = ChallengeTime.now(clock);
        challengeMapper.insertParticipant(ChallengeParticipant.builder()
                .challengeId(challenge.getChallengeId())
                .memberId(memberId)
                .joinedAt(now)
                .countingSince(now)
                .build());
        return challenge.getChallengeId();
    }

    /**
     * 관리자 공식 챌린지 개설 (F1320, is_official = 1). 입력 검증은 일반 개설과 같다.
     * 개설 상한 · 참여 상한은 보지 않고, 개설한 관리자는 자동으로 참여하지 않는다.
     */
    @Transactional
    public Long createOfficialChallenge(Long adminId, ChallengeCreateRequest request) {
        memberService.getActiveMember(adminId);
        Challenge challenge = toValidChallenge(adminId, request, ChallengeTime.today(clock), true);
        challengeMapper.insertChallenge(challenge);
        return challenge.getChallengeId();
    }

    private Challenge toValidChallenge(Long memberId, ChallengeCreateRequest request, LocalDate today,
                                       boolean official) {
        String title = request.title() == null ? "" : request.title().trim();
        if (title.length() < MIN_TITLE_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "챌린지 이름은 2 ~ 60자로 입력해 주세요.", "title");
        }
        GoalType goalType = GoalType.parseOrDefault(request.goalType());
        if (goalType == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "목표 유형을 다시 골라 주세요.", "goalType");
        }
        String category = normalizeCategory(request.category());

        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        if (start.isBefore(today) || start.isAfter(today.plusDays(MAX_START_AHEAD_DAYS))) {
            throw new BusinessException(ErrorCode.INVALID_CHALLENGE_PERIOD,
                    "시작일은 오늘부터 30일 안으로 골라 주세요.", "startDate");
        }
        long periodDays = ChronoUnit.DAYS.between(start, end) + 1;
        if (end.isBefore(start) || periodDays > MAX_PERIOD_DAYS) {
            throw new BusinessException(ErrorCode.INVALID_CHALLENGE_PERIOD,
                    "기간은 시작일부터 1 ~ 90일로 정해 주세요.", "endDate");
        }

        int maxTarget = goalType.maxTarget(periodDays);
        int target = request.targetCount();
        if (target < 1 || target > maxTarget) {
            throw new BusinessException(ErrorCode.INVALID_CHALLENGE_TARGET,
                    "목표 수치는 1 ~ " + maxTarget + " 사이로 정해 주세요.", "targetCount");
        }

        Integer dailyMin = null;
        if (goalType.usesDailyMin()) {
            dailyMin = request.dailyMin() == null ? 1 : request.dailyMin();
            if (dailyMin < 1 || dailyMin > MAX_DAILY_MIN) {
                throw new BusinessException(ErrorCode.INVALID_INPUT,
                        "하루 기준은 1 ~ 20문제로 정해 주세요.", "dailyMin");
            }
        }

        Integer maxParticipants = request.maxParticipants();
        if (maxParticipants != null && (maxParticipants < MIN_PARTICIPANTS || maxParticipants > MAX_PARTICIPANTS)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "정원은 2 ~ 500명으로 정하거나 비워 두세요.", "maxParticipants");
        }

        String imageUrl = StringUtils.hasText(request.imageUrl()) ? request.imageUrl().trim() : null;
        if (imageUrl != null && !HTTP_URL.matcher(imageUrl).matches()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    "이미지 주소는 http:// 또는 https:// 로 시작해야 해요.", "imageUrl");
        }

        return Challenge.builder()
                .creatorId(memberId)
                .title(title)
                .description(StringUtils.hasText(request.description()) ? request.description() : null)
                .category(category)
                .goalType(goalType.name())
                .targetCount(target)
                .dailyMin(dailyMin)
                .maxParticipants(maxParticipants)
                .imageUrl(imageUrl)
                .startDate(start)
                .endDate(end)
                .official(official)
                .build();
    }

    /** 생략 · 빈 값 · '전체' → '전체'. 그 밖에는 math_problems 의 실제 영역이어야 한다. */
    private String normalizeCategory(String category) {
        if (!StringUtils.hasText(category) || Challenge.ALL_CATEGORY.equals(category.trim())) {
            return Challenge.ALL_CATEGORY;
        }
        String trimmed = category.trim();
        if (!problemCategories().contains(trimmed)) {
            throw new BusinessException(ErrorCode.INVALID_CHALLENGE_CATEGORY);
        }
        return trimmed;
    }

    private Set<String> problemCategories() {
        Set<String> cached = problemCategories;
        if (cached == null) {
            cached = Set.copyOf(challengeMapper.findProblemCategories());
            problemCategories = cached;
        }
        return cached;
    }

    // ------------------------------------------------------------------ 목록 · 상세

    /**
     * F1312 챌린지 목록. 공식 챌린지가 먼저 나온다.
     * @param status   ongoing / upcoming / ended (생략하면 전체), 그 밖의 값은 400 (data.field = status)
     * @param joined   true 면 내가 참여한 챌린지만 (상태 무관, 로그인 필요)
     * @param myStatus 내 참여 저장 상태로 거른다 (IN_PROGRESS / COMPLETED / DROPPED, 로그인 필요)
     */
    public PageResponse<ChallengeSummaryResponse> getChallenges(String status, String category, String goalType,
                                                                boolean joined, String myStatus,
                                                                Long loginMemberId, int page, int size) {
        ChallengePhase phase = null;
        if (StringUtils.hasText(status)) {
            phase = ChallengePhase.parse(status);
            if (phase == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT,
                        "status 는 ongoing, upcoming, ended 중 하나여야 해요.", "status");
            }
        }
        GoalType type = null;
        if (StringUtils.hasText(goalType)) {
            type = GoalType.parse(goalType);
            if (type == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "목표 유형을 다시 골라 주세요.", "goalType");
            }
        }
        ParticipantStatus participantStatus = null;
        if (StringUtils.hasText(myStatus)) {
            participantStatus = ParticipantStatus.parse(myStatus);
            if (participantStatus == null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT,
                        "myStatus 는 IN_PROGRESS, COMPLETED, DROPPED 중 하나여야 해요.", "myStatus");
            }
        }
        boolean mine = joined || participantStatus != null;
        if (mine && loginMemberId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LocalDate today = ChallengeTime.today(clock);
        ChallengeSearchCondition condition = new ChallengeSearchCondition(
                phase != null ? phase.name() : null,
                today,
                StringUtils.hasText(category) ? category.trim() : null,
                type != null ? type.name() : null,
                mine ? loginMemberId : null,
                participantStatus != null ? participantStatus.name() : null,
                loginMemberId,
                safeSize,
                (long) safePage * safeSize);

        List<ChallengeSummaryResponse> content = challengeMapper.findAll(condition).stream()
                .map(row -> toSummary(row, today))
                .toList();
        long total = challengeMapper.countAll(condition);
        return PageResponse.of(content, safePage, safeSize, total);
    }

    /**
     * F1312 챌린지 상세 (참여자 랭킹 · 달성률 포함). 비로그인이면 myParticipation 은 null.
     * @param loginMemberId 로그인하지 않았으면 null
     */
    public ChallengeDetailResponse getChallenge(Long challengeId, Long loginMemberId) {
        ChallengeRow row = challengeMapper.findDetail(challengeId, loginMemberId);
        if (row == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        LocalDate today = ChallengeTime.today(clock);
        ChallengePhase phase = ChallengePhase.from(row.getStartDate(), row.getEndDate(), today);

        List<RankingItemResponse> ranking = challengeMapper.findRanking(challengeId, loginMemberId, RANKING_LIMIT)
                .stream()
                .map(r -> toRankingItem(r, phase, row.getTargetCount()))
                .toList();

        return new ChallengeDetailResponse(
                row.getChallengeId(), row.getTitle(), row.getCategory(), row.getGoalType(), row.getTargetCount(),
                row.getDailyMin(), row.getImageUrl(), row.getStartDate(), row.getEndDate(), phase.apiValue(),
                daysLeft(row, phase, today), row.isOfficial(), creatorOf(row), row.getParticipantCount(),
                row.getMaxParticipants(), row.getDescription(), row.getCreatedAt(),
                loginMemberId != null && loginMemberId.equals(row.getCreatorId()),
                myParticipation(row, phase, today, loginMemberId, ranking),
                ranking, ChallengeTier.thresholds(row.getTargetCount()));
    }

    private MyParticipationResponse myParticipation(ChallengeRow row, ChallengePhase phase, LocalDate today,
                                                    Long loginMemberId, List<RankingItemResponse> ranking) {
        if (row.getMyParticipantId() == null) {
            return null;
        }
        Integer rank = null;
        if (!ParticipantStatus.DROPPED.name().equals(row.getMyStatus())) {
            rank = ranking.stream()
                    .filter(item -> item.member().memberId().equals(loginMemberId))
                    .map(RankingItemResponse::rank)
                    .findFirst()
                    .orElseGet(() -> challengeMapper.findRankOf(
                            row.getChallengeId(), row.getMyCurrentCount(), row.getMyCompletedAt()));
        }
        List<LocalDate> activityDates = challengeMapper.findActivityDates(row.getMyParticipantId());
        Integer currentStreak = null;
        Integer bestStreak = null;
        Boolean streakAlive = null;
        GoalType goalType = GoalType.parse(row.getGoalType());
        if (goalType != null && goalType.isStreak()) {
            // 끝난 챌린지는 종료일 기준 (그 뒤 날짜는 원장에 없다)
            LocalDate reference = today.isAfter(row.getEndDate()) ? row.getEndDate() : today;
            currentStreak = ChallengeStreak.current(activityDates, reference);
            bestStreak = ChallengeStreak.longest(activityDates);
            streakAlive = phase == ChallengePhase.ONGOING
                    && ParticipantStatus.IN_PROGRESS.name().equals(row.getMyStatus()) && currentStreak > 0;
        }
        return new MyParticipationResponse(
                row.getMyParticipantId(), row.getMyStatus(), displayStatus(row.getMyStatus(), phase),
                row.getMyCurrentCount(), row.getTargetCount(), row.getMyProgressRate(),
                row.getMyJoinedAt(), row.getMyCountingSince(), row.getMyCompletedAt(), rank,
                activityDates,
                challengeMapper.countUnitsOn(row.getMyParticipantId(), today),
                challengeMapper.countLegacyUnits(row.getMyParticipantId()),
                ChallengeTier.of(row.getMyCurrentCount(), row.getTargetCount()),
                challengeMapper.findTierHistory(row.getMyParticipantId()),
                currentStreak, bestStreak, streakAlive);
    }

    private ChallengeSummaryResponse toSummary(ChallengeRow row, LocalDate today) {
        ChallengePhase phase = ChallengePhase.from(row.getStartDate(), row.getEndDate(), today);
        ChallengeSummaryResponse.MyProgress my = row.getMyParticipantId() == null ? null
                : new ChallengeSummaryResponse.MyProgress(row.getMyStatus(), displayStatus(row.getMyStatus(), phase),
                        row.getMyCurrentCount(), row.getMyProgressRate(),
                        ChallengeTier.of(row.getMyCurrentCount(), row.getTargetCount()));
        return new ChallengeSummaryResponse(
                row.getChallengeId(), row.getTitle(), row.getCategory(), row.getGoalType(), row.getTargetCount(),
                row.getDailyMin(), row.getImageUrl(), row.getStartDate(), row.getEndDate(), phase.apiValue(),
                daysLeft(row, phase, today), row.isOfficial(), creatorOf(row), row.getParticipantCount(),
                row.getMaxParticipants(), my, ChallengeTier.thresholds(row.getTargetCount()));
    }

    private RankingItemResponse toRankingItem(RankingRow r, ChallengePhase phase, int target) {
        return new RankingItemResponse(
                r.getRank(), new WriterResponse(r.getMemberId(), r.getNickname(), false),
                r.getCurrentCount(), r.getProgressRate(), r.getStatus(), displayStatus(r.getStatus(), phase),
                r.getCompletedAt(), r.isFollowedByMe(), r.isFollowsMe(), ChallengeTier.of(r.getCurrentCount(), target));
    }

    private static WriterResponse creatorOf(ChallengeRow row) {
        return new WriterResponse(row.getCreatorId(), row.getCreatorNickname(), row.isCreatorWithdrawn());
    }

    /** ongoing: 종료일까지, upcoming: 시작일까지, ended: 0 */
    private static long daysLeft(ChallengeRow row, ChallengePhase phase, LocalDate today) {
        return switch (phase) {
            case ONGOING -> ChronoUnit.DAYS.between(today, row.getEndDate());
            case UPCOMING -> ChronoUnit.DAYS.between(today, row.getStartDate());
            case ENDED -> 0;
        };
    }

    // ------------------------------------------------------------------ 참여 · 취소 · 삭제

    /**
     * F1313 참여 · 재참여 (설계 §6-1). 판정 순서: 존재(404) → 종료(409) → 내 상태(409) → 참여 상한(409) → 정원(409).
     * 취소(DROPPED)했던 참여는 같은 행을 되살린다: 진행도 유지, counting_since = 지금.
     * 잠금: challenge FOR UPDATE (정원 판정 직렬화) → 내 참여 행 FOR UPDATE.
     */
    @Transactional
    public ChallengeJoinResponse join(Long memberId, Long challengeId) {
        memberService.getActiveMember(memberId);
        Challenge challenge = challengeMapper.lockForUpdate(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        LocalDate today = ChallengeTime.today(clock);
        if (challenge.phase(today) == ChallengePhase.ENDED) {
            throw new BusinessException(ErrorCode.CHALLENGE_ENDED);
        }
        ChallengeParticipant mine = challengeMapper.lockParticipant(challengeId, memberId);
        if (mine != null && mine.statusEnum() != ParticipantStatus.DROPPED) {
            throw new BusinessException(ErrorCode.ALREADY_JOINED_CHALLENGE);
        }
        if (challengeMapper.countActiveJoins(memberId, today) >= MAX_ACTIVE_JOINS) {
            throw new BusinessException(ErrorCode.CHALLENGE_JOIN_LIMIT_EXCEEDED);
        }
        if (challenge.getMaxParticipants() != null
                && challengeMapper.countSeatsForShare(challengeId) >= challenge.getMaxParticipants()) {
            throw new BusinessException(ErrorCode.CHALLENGE_FULL);
        }

        LocalDateTime now = ChallengeTime.now(clock);
        if (mine == null) {
            ChallengeParticipant created = ChallengeParticipant.builder()
                    .challengeId(challengeId)
                    .memberId(memberId)
                    .joinedAt(now)
                    .countingSince(now)
                    .build();
            challengeMapper.insertParticipant(created);
            return new ChallengeJoinResponse(created.getParticipantId(), ParticipantStatus.IN_PROGRESS.name(),
                    0, ChallengeParticipant.progressRate(0, challenge.getTargetCount()), false);
        }
        challengeMapper.rejoinParticipant(mine.getParticipantId(), now);
        return new ChallengeJoinResponse(mine.getParticipantId(), ParticipantStatus.IN_PROGRESS.name(),
                mine.getCurrentCount(), mine.getProgressRate(), true);
    }

    /**
     * F1313 참여 취소 (설계 §6-2). 진행도 · 원장은 남기고 DROPPED 로 바꾼다. 개설자도 취소할 수 있다(소유권은 유지, Q3).
     * 잠금: challenge FOR SHARE → 내 참여 행 FOR UPDATE.
     */
    @Transactional
    public ChallengeLeaveResponse leave(Long memberId, Long challengeId) {
        memberService.getActiveMember(memberId);
        Challenge challenge = challengeMapper.lockForShare(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        ChallengeParticipant mine = challengeMapper.lockParticipant(challengeId, memberId);
        if (mine == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_PARTICIPANT_NOT_FOUND);
        }
        switch (mine.statusEnum()) {
            case COMPLETED -> throw new BusinessException(ErrorCode.CHALLENGE_ALREADY_COMPLETED);
            case DROPPED -> throw new BusinessException(ErrorCode.CHALLENGE_NOT_IN_PROGRESS);
            case IN_PROGRESS -> {
                if (challenge.phase(ChallengeTime.today(clock)) == ChallengePhase.ENDED) {
                    throw new BusinessException(ErrorCode.CHALLENGE_ENDED);
                }
            }
        }
        challengeMapper.dropParticipant(mine.getParticipantId(), ChallengeTime.now(clock));
        return new ChallengeLeaveResponse(ParticipantStatus.DROPPED.name(), mine.getCurrentCount(),
                mine.getProgressRate());
    }

    /**
     * F1312 챌린지 삭제 (개설자 본인, 설계 §6-4). 판정 순서: 존재(404) → 개설자(403) → 다른 참여자 기여(409).
     * 기여 = 개설자 외 참여자의 current_count > 0 (DROPPED 포함). 없으면 참여 행 · 원장이 CASCADE 로 함께 지워진다.
     * 잠금: challenge FOR UPDATE → 참여 행 FOR UPDATE (판정 뒤 새 기여가 끼어들지 못하게).
     */
    @Transactional
    public void deleteChallenge(Long memberId, Long challengeId) {
        memberService.getActiveMember(memberId);
        Challenge challenge = challengeMapper.lockForUpdate(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        if (!challenge.getCreatorId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_CHALLENGE_CREATOR);
        }
        if (challengeMapper.countOtherContributorsForUpdate(challengeId, memberId) > 0) {
            throw new BusinessException(ErrorCode.CHALLENGE_HAS_CONTRIBUTIONS);
        }
        challengeMapper.deleteChallenge(challengeId);
    }

    /**
     * F1313 진행도 재동기화 (PATCH /progress, 설계 §4-5 · §6-3). 요청 본문은 읽지 않는다. 같은 요청을 여러 번 보내도 결과가 같다.
     * 미참여 404 · DROPPED 409 · COMPLETED 는 현재 값 그대로(addedCount 0) · IN_PROGRESS 는 서버 기록으로 다시 계산.
     * 잠금: challenge FOR SHARE → 내 참여 행 FOR UPDATE → 원장.
     */
    @Transactional
    public ChallengeProgressResponse syncProgress(Long memberId, Long challengeId) {
        memberService.getActiveMember(memberId);
        Challenge challenge = challengeMapper.lockForShare(challengeId);
        if (challenge == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_NOT_FOUND);
        }
        ChallengeParticipant mine = challengeMapper.lockParticipant(challengeId, memberId);
        if (mine == null) {
            throw new BusinessException(ErrorCode.CHALLENGE_PARTICIPANT_NOT_FOUND);
        }
        return switch (mine.statusEnum()) {
            case DROPPED -> throw new BusinessException(ErrorCode.CHALLENGE_NOT_IN_PROGRESS);
            case COMPLETED -> ChallengeProgressService.toProgressResponse(
                    challenge, mine, challenge.phase(ChallengeTime.today(clock)), 0, false, null);
            case IN_PROGRESS -> progressService.resync(challenge, mine);
        };
    }

    static String displayStatus(String storedStatus, ChallengePhase phase) {
        DisplayStatus display = DisplayStatus.of(storedStatus, phase);
        return display == null ? null : display.name();
    }
}
