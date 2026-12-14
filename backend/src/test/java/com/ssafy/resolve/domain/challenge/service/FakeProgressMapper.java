package com.ssafy.resolve.domain.challenge.service;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * ChallengeProgressMapper 의 메모리 구현. ChallengeProgressMapper.xml 의 조건을 그대로 옮겼다.
 * 원장은 (participant_id, unit_key) 유니크 → INSERT IGNORE 는 새 단위일 때만 1 을 돌려준다.
 * calls 에 호출 순서를 남겨 잠금 순서를 검사한다.
 */
public class FakeProgressMapper implements ChallengeProgressMapper {

    record Detail(long detailId, long memberId, long problemId, String category, boolean correct,
                  LocalDateTime solvedAt) {
    }

    final Map<Long, Challenge> challenges = new TreeMap<>();
    final Map<Long, ChallengeParticipant> participants = new LinkedHashMap<>();
    final Map<Long, LinkedHashMap<String, ProgressUnit>> ledger = new LinkedHashMap<>();
    final List<Detail> details = new ArrayList<>();
    final List<String> calls = new ArrayList<>();
    /** challenge_tier_log: participantId → (tier → reached_at) */
    final Map<Long, LinkedHashMap<String, LocalDateTime>> tierLog = new LinkedHashMap<>();
    private long nextDetailId = 1000;

    Challenge challenge(long id, String goalType, String category, int target, Integer dailyMin,
                        LocalDate start, LocalDate end) {
        Challenge c = Challenge.builder().challengeId(id).creatorId(99L).title("챌린지 " + id).goalType(goalType)
                .category(category).targetCount(target).dailyMin(dailyMin).startDate(start).endDate(end).build();
        challenges.put(id, c);
        return c;
    }

    ChallengeParticipant join(long participantId, Challenge c, long memberId, LocalDateTime since) {
        ChallengeParticipant p = ChallengeParticipant.builder().participantId(participantId)
                .challengeId(c.getChallengeId()).memberId(memberId).currentCount(0)
                .progressRate(new BigDecimal("0.00")).status("IN_PROGRESS").joinedAt(since).countingSince(since)
                .build();
        participants.put(participantId, p);
        return p;
    }

    long solve(long memberId, long problemId, String category, boolean correct, LocalDateTime at) {
        long id = nextDetailId++;
        details.add(new Detail(id, memberId, problemId, category, correct, at));
        return id;
    }

    int ledgerSize(long participantId) {
        return ledger.getOrDefault(participantId, new LinkedHashMap<>()).size();
    }

    Set<String> units(long participantId) {
        return ledger.getOrDefault(participantId, new LinkedHashMap<>()).keySet();
    }

    @Override
    public List<Challenge> lockActiveChallenges(Long memberId, LocalDate today, List<String> goalTypes,
                                                String category) {
        calls.add("lockActiveChallenges");
        Set<Long> mine = participants.values().stream()
                .filter(p -> p.getMemberId().equals(memberId) && "IN_PROGRESS".equals(p.getStatus()))
                .map(ChallengeParticipant::getChallengeId).collect(Collectors.toSet());
        return challenges.values().stream()
                .filter(c -> mine.contains(c.getChallengeId()))
                .filter(c -> !today.isBefore(c.getStartDate()) && !today.isAfter(c.getEndDate()))
                .filter(c -> goalTypes.contains(c.getGoalType()))
                .filter(c -> "전체".equals(c.getCategory()) || c.getCategory().equals(category))
                .sorted(Comparator.comparing(Challenge::getChallengeId))
                .toList();
    }

    @Override
    public List<ChallengeParticipant> lockMyParticipations(Long memberId, List<Long> challengeIds) {
        calls.add("lockMyParticipations");
        return participants.values().stream()
                .filter(p -> p.getMemberId().equals(memberId) && "IN_PROGRESS".equals(p.getStatus())
                        && challengeIds.contains(p.getChallengeId()))
                .sorted(Comparator.comparing(ChallengeParticipant::getChallengeId))
                .map(FakeProgressMapper::copy)
                .toList();
    }

    @Override
    public int countDistinctProblemsOn(Long memberId, LocalDateTime from, LocalDateTime to, String category) {
        calls.add("countDistinctProblemsOn");
        return (int) details.stream()
                .filter(d -> d.memberId() == memberId && !d.solvedAt().isBefore(from) && d.solvedAt().isBefore(to))
                .filter(d -> category == null || category.equals(d.category()))
                .map(Detail::problemId).distinct().count();
    }

    @Override
    public int insertProgressIgnore(Long participantId, String unitKey, LocalDate activityDate, Long sourceDetailId) {
        calls.add("insertProgressIgnore");
        LinkedHashMap<String, ProgressUnit> rows = ledger.computeIfAbsent(participantId, k -> new LinkedHashMap<>());
        if (rows.containsKey(unitKey)) {
            return 0;
        }
        rows.put(unitKey, new ProgressUnit(unitKey, activityDate, sourceDetailId));
        return 1;
    }

    @Override
    public int updateProgress(Long participantId, int currentCount, BigDecimal progressRate, String status,
                              LocalDateTime completedAt) {
        calls.add("updateProgress");
        ChallengeParticipant p = participants.get(participantId);
        if (p == null || !"IN_PROGRESS".equals(p.getStatus())) {
            return 0;
        }
        p.setCurrentCount(currentCount);
        p.setProgressRate(progressRate);
        p.setStatus(status);
        p.setCompletedAt(completedAt);
        return 1;
    }

    private List<Detail> inRange(Long memberId, LocalDateTime from, LocalDateTime to, String category) {
        return details.stream()
                .filter(d -> d.memberId() == memberId && !d.solvedAt().isBefore(from) && d.solvedAt().isBefore(to))
                .filter(d -> category == null || category.equals(d.category()))
                .toList();
    }

    @Override
    public List<ProgressUnit> findProblemUnits(Long memberId, LocalDateTime from, LocalDateTime to,
                                               boolean correctOnly, String category) {
        calls.add("findProblemUnits");
        Map<Long, Detail> first = new LinkedHashMap<>();
        inRange(memberId, from, to, category).stream()
                .filter(d -> !correctOnly || d.correct())
                .forEach(d -> first.putIfAbsent(d.problemId(), d));
        return first.values().stream()
                .map(d -> new ProgressUnit("P:" + d.problemId(), d.solvedAt().toLocalDate(), d.detailId()))
                .toList();
    }

    @Override
    public List<ProgressUnit> findDayUnits(Long memberId, LocalDateTime from, LocalDateTime to, String category,
                                           int dailyMin) {
        calls.add("findDayUnits");
        Map<LocalDate, List<Detail>> byDay = inRange(memberId, from, to, category).stream()
                .collect(Collectors.groupingBy(d -> d.solvedAt().toLocalDate(), TreeMap::new, Collectors.toList()));
        List<ProgressUnit> units = new ArrayList<>();
        byDay.forEach((day, list) -> {
            if (list.stream().map(Detail::problemId).collect(Collectors.toCollection(HashSet::new)).size()
                    >= dailyMin) {
                units.add(new ProgressUnit("D:" + day, day, list.get(0).detailId()));
            }
        });
        return units;
    }

    @Override
    public int insertProgressUnitsIgnore(Long participantId, List<ProgressUnit> units) {
        calls.add("insertProgressUnitsIgnore");
        int inserted = 0;
        for (ProgressUnit u : units) {
            LinkedHashMap<String, ProgressUnit> rows = ledger.computeIfAbsent(participantId,
                    k -> new LinkedHashMap<>());
            if (!rows.containsKey(u.getUnitKey())) {
                rows.put(u.getUnitKey(), u);
                inserted++;
            }
        }
        return inserted;
    }

    @Override
    public int countProgress(Long participantId) {
        calls.add("countProgress");
        return ledgerSize(participantId);
    }

    @Override
    public List<LocalDate> findLedgerDates(Long participantId) {
        calls.add("findLedgerDates");
        return ledger.getOrDefault(participantId, new LinkedHashMap<>()).values().stream()
                .map(ProgressUnit::getActivityDate).filter(java.util.Objects::nonNull).distinct().sorted().toList();
    }

    @Override
    public int insertTierIgnore(Long participantId, String tier, LocalDateTime reachedAt) {
        calls.add("insertTierIgnore");
        LinkedHashMap<String, LocalDateTime> rows = tierLog.computeIfAbsent(participantId, k -> new LinkedHashMap<>());
        if (rows.containsKey(tier)) {
            return 0;
        }
        rows.put(tier, reachedAt);
        return 1;
    }

    Set<String> tiers(long participantId) {
        return tierLog.getOrDefault(participantId, new LinkedHashMap<>()).keySet();
    }

    static ChallengeParticipant copy(ChallengeParticipant p) {
        return ChallengeParticipant.builder().participantId(p.getParticipantId()).challengeId(p.getChallengeId())
                .memberId(p.getMemberId()).currentCount(p.getCurrentCount()).progressRate(p.getProgressRate())
                .status(p.getStatus()).joinedAt(p.getJoinedAt()).countingSince(p.getCountingSince())
                .completedAt(p.getCompletedAt()).droppedAt(p.getDroppedAt()).build();
    }
}
