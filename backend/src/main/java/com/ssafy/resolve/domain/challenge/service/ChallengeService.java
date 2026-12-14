package com.ssafy.resolve.domain.challenge.service;

import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.dto.ChallengeDetailResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengePhase;
import com.ssafy.resolve.domain.challenge.dto.ChallengeRow;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSearchCondition;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSummaryResponse;
import com.ssafy.resolve.domain.challenge.dto.DisplayStatus;
import com.ssafy.resolve.domain.challenge.dto.GoalType;
import com.ssafy.resolve.domain.challenge.dto.MyParticipationResponse;
import com.ssafy.resolve.domain.challenge.dto.ParticipantStatus;
import com.ssafy.resolve.domain.challenge.dto.RankingItemResponse;
import com.ssafy.resolve.domain.challenge.dto.RankingRow;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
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

/** F1312 ~ F1313 챌린지 개설 · 목록 · 상세 (설계 §4, §6) */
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
        Challenge challenge = toValidChallenge(memberId, request, today);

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

    private Challenge toValidChallenge(Long memberId, ChallengeCreateRequest request, LocalDate today) {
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

        int maxTarget = goalType == GoalType.STUDY_DAYS ? (int) periodDays : goalType.maxTarget();
        int target = request.targetCount();
        if (target < 1 || target > maxTarget) {
            throw new BusinessException(ErrorCode.INVALID_CHALLENGE_TARGET,
                    "목표 수치는 1 ~ " + maxTarget + " 사이로 정해 주세요.", "targetCount");
        }

        Integer dailyMin = null;
        if (goalType == GoalType.STUDY_DAYS) {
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
                .official(false)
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
                .map(r -> toRankingItem(r, phase))
                .toList();

        return new ChallengeDetailResponse(
                row.getChallengeId(), row.getTitle(), row.getCategory(), row.getGoalType(), row.getTargetCount(),
                row.getDailyMin(), row.getImageUrl(), row.getStartDate(), row.getEndDate(), phase.apiValue(),
                daysLeft(row, phase, today), row.isOfficial(), creatorOf(row), row.getParticipantCount(),
                row.getMaxParticipants(), row.getDescription(), row.getCreatedAt(),
                loginMemberId != null && loginMemberId.equals(row.getCreatorId()),
                myParticipation(row, phase, today, loginMemberId, ranking),
                ranking);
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
        return new MyParticipationResponse(
                row.getMyParticipantId(), row.getMyStatus(), displayStatus(row.getMyStatus(), phase),
                row.getMyCurrentCount(), row.getTargetCount(), row.getMyProgressRate(),
                row.getMyJoinedAt(), row.getMyCountingSince(), row.getMyCompletedAt(), rank,
                challengeMapper.findActivityDates(row.getMyParticipantId()),
                challengeMapper.countUnitsOn(row.getMyParticipantId(), today));
    }

    private ChallengeSummaryResponse toSummary(ChallengeRow row, LocalDate today) {
        ChallengePhase phase = ChallengePhase.from(row.getStartDate(), row.getEndDate(), today);
        ChallengeSummaryResponse.MyProgress my = row.getMyParticipantId() == null ? null
                : new ChallengeSummaryResponse.MyProgress(row.getMyStatus(), displayStatus(row.getMyStatus(), phase),
                        row.getMyCurrentCount(), row.getMyProgressRate());
        return new ChallengeSummaryResponse(
                row.getChallengeId(), row.getTitle(), row.getCategory(), row.getGoalType(), row.getTargetCount(),
                row.getDailyMin(), row.getImageUrl(), row.getStartDate(), row.getEndDate(), phase.apiValue(),
                daysLeft(row, phase, today), row.isOfficial(), creatorOf(row), row.getParticipantCount(),
                row.getMaxParticipants(), my);
    }

    private RankingItemResponse toRankingItem(RankingRow r, ChallengePhase phase) {
        return new RankingItemResponse(
                r.getRank(), new WriterResponse(r.getMemberId(), r.getNickname(), false),
                r.getCurrentCount(), r.getProgressRate(), r.getStatus(), displayStatus(r.getStatus(), phase),
                r.getCompletedAt(), r.isFollowedByMe(), r.isFollowsMe());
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

    static String displayStatus(String storedStatus, ChallengePhase phase) {
        DisplayStatus display = DisplayStatus.of(storedStatus, phase);
        return display == null ? null : display.name();
    }
}
