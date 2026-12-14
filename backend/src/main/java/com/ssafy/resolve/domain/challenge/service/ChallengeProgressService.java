package com.ssafy.resolve.domain.challenge.service;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengePhase;
import com.ssafy.resolve.domain.challenge.dto.ChallengeProgressResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTier;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTierReached;
import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.dto.DisplayStatus;
import com.ssafy.resolve.domain.challenge.dto.ParticipantStatus;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import com.ssafy.resolve.domain.challenge.service.reward.ChallengeRewardPolicy;
import com.ssafy.resolve.domain.challenge.service.rule.GoalRule;
import com.ssafy.resolve.domain.challenge.service.rule.GoalRules;
import com.ssafy.resolve.domain.challenge.service.rule.ProgressEvent;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 챌린지 진행도 자동 반영 · 재동기화 (설계 §5, R6).
 *
 * <p>문제 제출 · 쌍둥이 극복과 <b>같은 트랜잭션</b>(REQUIRED)에서 직접 호출된다. 예외는 삼키지 않고 그대로 올려 보내므로
 * 챌린지 반영이 실패하면 제출도 함께 롤백된다 (§5-1). 중복 방지는 원장 유니크 키 + INSERT IGNORE 로만 하며,
 * 영향 행 수가 1일 때만 current_count 를 올린다. 잠금 순서: challenge(FOR SHARE) → 내 참여 행(FOR UPDATE) → 원장.
 */
@Service
public class ChallengeProgressService {

    private final ChallengeProgressMapper progressMapper;
    private final ChallengeRewardPolicy rewardPolicy;
    private final Clock clock;
    private final GoalRules rules;

    public ChallengeProgressService(ChallengeProgressMapper progressMapper, ChallengeRewardPolicy rewardPolicy,
                                    Clock clock) {
        this.progressMapper = progressMapper;
        this.rewardPolicy = rewardPolicy;
        this.clock = clock;
        this.rules = GoalRules.defaults(progressMapper);
    }

    /**
     * 문제 제출 1건 반영 (F1301 · 진단 · 쌍둥이 문제 제출).
     * SOLVE_COUNT: 문제 단위, CORRECT_COUNT: 정답일 때만 문제 단위, STUDY_DAYS: 그날 서로 다른 문제가 dailyMin 개 이상이면 날짜 단위.
     * @param category 제출한 문제의 영역
     * @return 이번 제출로 +1 된 챌린지 (없으면 빈 목록)
     */
    @Transactional
    public List<ChallengeUpdateResponse> onProblemSubmitted(Long memberId, Long detailId, Long problemId,
                                                            String category, boolean correct) {
        return apply(ProgressEvent.problemSubmitted(memberId, detailId, problemId, category, correct,
                ChallengeTime.today(clock)));
    }

    /**
     * 오답 극복(is_resolved 0 → 1) 1건 반영. WRONG_RESOLVE 만, 원래 오답 문제의 영역으로 판정한다.
     * 이미 극복한 오답이면 호출하지 않는다(호출부가 markResolved 영향 행 수로 판단).
     */
    @Transactional
    public List<ChallengeUpdateResponse> onWrongNoteResolved(Long memberId, Long wrongDetailId,
                                                             String originalCategory) {
        return apply(ProgressEvent.wrongNoteResolved(memberId, wrongDetailId, originalCategory,
                ChallengeTime.today(clock)));
    }

    /** 사건 1건을 그 사건을 듣는 유형의 내 진행 중 챌린지에 반영한다. 유형별 차이는 GoalRule 이 정한다. */
    private List<ChallengeUpdateResponse> apply(ProgressEvent event) {
        List<String> goalTypes = rules.typesListeningTo(event);
        if (goalTypes.isEmpty()) {
            return List.of();
        }
        Long memberId = event.memberId();
        // ① 대상 챌린지 공유 잠금 (challenge_id 순)
        List<Challenge> challenges = progressMapper.lockActiveChallenges(memberId, event.today(), goalTypes,
                event.category());
        if (challenges.isEmpty()) {
            return List.of();
        }
        // ② 내 참여 행 배타 잠금 (challenge_id 순, IN_PROGRESS 만 다시 확인)
        Map<Long, ChallengeParticipant> participants = progressMapper.lockMyParticipations(memberId,
                        challenges.stream().map(Challenge::getChallengeId).toList())
                .stream()
                .collect(Collectors.toMap(ChallengeParticipant::getChallengeId, Function.identity()));

        List<ChallengeUpdateResponse> updates = new ArrayList<>();
        for (Challenge challenge : challenges) {
            ChallengeParticipant participant = participants.get(challenge.getChallengeId());
            if (participant == null) {
                continue;
            }
            GoalRule rule = rules.of(challenge.goalTypeEnum());
            String unitKey = rule.unitOf(event, challenge, participant);
            if (unitKey == null) {
                continue;
            }
            // ③ 원장: 새 단위일 때만 1
            int inserted = progressMapper.insertProgressIgnore(
                    participant.getParticipantId(), unitKey, event.today(), event.sourceDetailId());
            if (inserted != 1) {
                continue;
            }
            // ④ 진행도 반영 (목표에서 멈춤, 줄지 않음)
            int next = Math.min(rule.countAfterInsert(challenge, participant), challenge.getTargetCount());
            if (next <= participant.getCurrentCount()) {
                continue;
            }
            updates.add(advance(challenge, participant, next, participant.getCurrentCount()));
        }
        return updates;
    }

    /**
     * 진행도 UPDATE. 이번에 목표에 닿으면 COMPLETED + completed_at, 완주 훅 1번.
     * 이어서 (이전 값, 새 값] 사이에서 지난 등급을 challenge_tier_log 에 INSERT IGNORE 하고, 새로 들어간 단계마다 등급 훅 1번 (§14-3).
     * 잠금 순서: challenge → participant → 원장 → 등급 기록.
     * @param tierFrom 등급을 확인할 시작 값 (보통 이전 진행 값, 재동기화는 0 으로 빠진 단계까지 채운다)
     */
    private ChallengeUpdateResponse advance(Challenge challenge, ChallengeParticipant participant, int nextCount,
                                            int tierFrom) {
        int target = challenge.getTargetCount();
        BigDecimal rate = ChallengeParticipant.progressRate(nextCount, target);
        boolean completed = nextCount >= target;
        LocalDateTime now = ChallengeTime.now(clock);
        LocalDateTime completedAt = completed ? now : null;
        progressMapper.updateProgress(participant.getParticipantId(), nextCount, rate,
                completed ? ParticipantStatus.COMPLETED.name() : ParticipantStatus.IN_PROGRESS.name(), completedAt);

        String newTier = null;
        for (ChallengeTier.Threshold threshold : ChallengeTier.crossed(tierFrom, nextCount, target)) {
            if (progressMapper.insertTierIgnore(participant.getParticipantId(), threshold.tier(), now) != 1) {
                continue;
            }
            newTier = threshold.tier();
            rewardPolicy.onTierReached(new ChallengeTierReached(participant.getParticipantId(),
                    challenge.getChallengeId(), participant.getMemberId(), challenge.isOfficial(), threshold.tier(),
                    now));
        }
        if (completed) {
            rewardPolicy.onChallengeCompleted(new ChallengeCompletion(participant.getParticipantId(),
                    challenge.getChallengeId(), participant.getMemberId(), challenge.isOfficial(), completedAt));
        }
        return new ChallengeUpdateResponse(challenge.getChallengeId(), challenge.getTitle(), challenge.getGoalType(),
                nextCount, target, rate, completed, ChallengeTier.of(nextCount, target), newTier);
    }

    /**
     * PATCH /progress 재동기화 (설계 §5-4). 호출부(ChallengeService)가 challenge FOR SHARE → 내 참여 행 FOR UPDATE 를
     * 잡은 뒤, 참여가 IN_PROGRESS 일 때만 부른다.
     * 현재 활동 구간 [max(start_date 00:00, counting_since), min(end_date + 1일 00:00, 지금)) 의 빠진 단위를 원장에 추가만 하고,
     * current_count = LEAST(원장 행 수, target) 로 다시 맞춘다. 원장은 CASCADE 외에는 지워지지 않으므로 값은 줄지 않는다.
     * WRONG_RESOLVE 는 극복 시각이 기록되지 않아 백필하지 않고 원장 수만 다시 센다 (Q5).
     */
    @Transactional
    public ChallengeProgressResponse resync(Challenge challenge, ChallengeParticipant participant) {
        LocalDateTime now = ChallengeTime.now(clock);
        LocalDate today = ChallengeTime.today(clock);
        LocalDateTime from = later(challenge.getStartDate().atStartOfDay(), participant.getCountingSince());
        LocalDateTime periodEnd = challenge.getEndDate().plusDays(1).atStartOfDay();
        LocalDateTime to = now.isBefore(periodEnd) ? now.plusSeconds(1) : periodEnd;

        int added = 0;
        GoalRule rule = rules.of(challenge.goalTypeEnum());
        if (from.isBefore(to)) {
            List<ProgressUnit> units = rule.resyncUnits(challenge, participant, from, to);
            if (!units.isEmpty()) {
                added = progressMapper.insertProgressUnitsIgnore(participant.getParticipantId(), units);
            }
        }

        int target = challenge.getTargetCount();
        int nextCount = Math.min(rule.measure(challenge, participant), target);
        ChallengePhase phase = challenge.phase(today);
        if (nextCount == participant.getCurrentCount() && nextCount < target) {
            return toProgressResponse(challenge, participant, phase, added, false, null);
        }
        ChallengeUpdateResponse update = advance(challenge, participant, nextCount, 0);
        participant.setCurrentCount(update.currentCount());
        participant.setProgressRate(update.progressRate());
        if (update.newlyCompleted()) {
            participant.setStatus(ParticipantStatus.COMPLETED.name());
            participant.setCompletedAt(now);
        }
        return toProgressResponse(challenge, participant, phase, added, update.newlyCompleted(), update.newTier());
    }

    /** 응답 조립 (재동기화 · COMPLETED 그대로 돌려줄 때 공용) */
    public static ChallengeProgressResponse toProgressResponse(Challenge challenge, ChallengeParticipant participant,
                                                               ChallengePhase phase, int added,
                                                               boolean newlyCompleted, String newTier) {
        DisplayStatus display = DisplayStatus.of(participant.getStatus(), phase);
        return new ChallengeProgressResponse(challenge.getChallengeId(), participant.getCurrentCount(),
                challenge.getTargetCount(),
                participant.getProgressRate() != null ? participant.getProgressRate()
                        : ChallengeParticipant.progressRate(participant.getCurrentCount(), challenge.getTargetCount()),
                participant.getStatus(), display == null ? null : display.name(), participant.getCompletedAt(),
                added, newlyCompleted, ChallengeTier.of(participant.getCurrentCount(), challenge.getTargetCount()),
                newTier);
    }

    private static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return b != null && b.isAfter(a) ? b : a;
    }
}
