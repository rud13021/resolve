package com.ssafy.resolve.domain.challenge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCompletion;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengeProgressResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeTierReached;
import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.dto.ProgressUnit;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.challenge.service.reward.ChallengeRewardPolicy;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 진행도 자동 반영 · 재동기화 (설계 §5, §10-1 · §10-2). 원장 유니크 키를 흉내 내는 FakeProgressMapper 로 검증한다.
 * 시각은 KST 로 고정하며, 시스템 기본 시간대(UTC 로 둠)와 무관하게 KST 날짜를 쓰는지도 함께 본다.
 */
class ChallengeProgressServiceTest {

    private static final long ME = 1L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    private static final LocalDateTime NOON = TODAY.atTime(12, 0);
    private static final LocalDateTime JOINED = TODAY.minusDays(3).atTime(9, 0);

    /** KST 벽시계 시각을 바꿀 수 있는 Clock. zone 은 UTC 로 두어 withZone(KST) 변환이 필요하게 만든다. */
    static final class KstClock extends Clock {
        private Instant instant;

        KstClock(LocalDateTime kst) {
            set(kst);
        }

        void set(LocalDateTime kst) {
            instant = kst.atZone(ChallengeTime.KST).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private FakeProgressMapper fake;
    private ChallengeRewardPolicy reward;
    private KstClock clock;
    private ChallengeProgressService service;

    @BeforeEach
    void setUp() {
        fake = new FakeProgressMapper();
        reward = mock(ChallengeRewardPolicy.class);
        clock = new KstClock(NOON);
        service = new ChallengeProgressService(fake, reward, clock);
    }

    private Challenge ongoing(long id, String type, String category, int target) {
        return fake.challenge(id, type, category, target, "STUDY_DAYS".equals(type) ? 3 : null,
                TODAY.minusDays(5), TODAY.plusDays(10));
    }

    /** 문제 제출 1건: 풀이 기록을 남기고(같은 트랜잭션에서 insertDetail 한 것과 같음) 챌린지에 반영한다. */
    private List<ChallengeUpdateResponse> submit(long problemId, String category, boolean correct) {
        LocalDateTime at = LocalDateTime.now(clock.withZone(ChallengeTime.KST));
        long detailId = fake.solve(ME, problemId, category, correct, at);
        return service.onProblemSubmitted(ME, detailId, problemId, category, correct);
    }

    private ChallengeParticipant p(long participantId) {
        return fake.participants.get(participantId);
    }

    // T-P1
    @Test
    void 문제를_내면_SOLVE_COUNT_가_1_오르고_원장에_문제_단위가_남는다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 100), ME, JOINED);
        List<ChallengeUpdateResponse> updates = submit(42, "기하", false);

        assertThat(updates).hasSize(1);
        assertThat(updates.get(0).currentCount()).isEqualTo(1);
        assertThat(updates.get(0).progressRate()).isEqualByComparingTo("1.00");
        assertThat(updates.get(0).newlyCompleted()).isFalse();
        assertThat(fake.units(10)).containsExactly("P:42");
        assertThat(fake.ledger.get(10L).get("P:42").getActivityDate()).isEqualTo(TODAY);
        assertThat(p(10).getCurrentCount()).isEqualTo(1);
        // 잠금 순서: challenge → participant → 원장 → 진행도
        assertThat(fake.calls).containsExactly(
                "lockActiveChallenges", "lockMyParticipations", "insertProgressIgnore", "updateProgress");
    }

    // T-P2
    @Test
    void 같은_문제를_다시_내도_증가하지_않는다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 100), ME, JOINED);
        submit(42, "기하", false);
        assertThat(submit(42, "기하", true)).isEmpty();
        assertThat(submit(42, "기하", false)).isEmpty();
        assertThat(p(10).getCurrentCount()).isEqualTo(1);
        assertThat(fake.ledgerSize(10)).isEqualTo(1);
    }

    // T-P3 · T-P4 · T-P23
    @Test
    void 오답은_SOLVE_COUNT_만_정답은_CORRECT_COUNT_도_한_번만() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 100), ME, JOINED);
        fake.join(20, ongoing(2, "CORRECT_COUNT", "전체", 100), ME, JOINED);

        List<ChallengeUpdateResponse> wrong = submit(7, "함수", false);
        assertThat(wrong).extracting(ChallengeUpdateResponse::challengeId).containsExactly(1L);
        assertThat(p(20).getCurrentCount()).isZero();

        List<ChallengeUpdateResponse> right = submit(7, "함수", true);
        assertThat(right).extracting(ChallengeUpdateResponse::challengeId).containsExactly(2L);
        assertThat(p(10).getCurrentCount()).isEqualTo(1);
        assertThat(p(20).getCurrentCount()).isEqualTo(1);

        assertThat(submit(7, "함수", true)).isEmpty();
        assertThat(p(20).getCurrentCount()).isEqualTo(1);
    }

    // T-P5 · T-P6 · T-P7
    @Test
    void STUDY_DAYS_는_그날_서로_다른_문제_dailyMin_개부터_하루_인정() {
        fake.join(10, ongoing(1, "STUDY_DAYS", "전체", 14), ME, JOINED);
        assertThat(submit(1, "기하", true)).isEmpty();
        assertThat(submit(2, "기하", false)).isEmpty();
        assertThat(submit(2, "기하", true)).isEmpty();          // 같은 문제 반복은 1개로 센다
        assertThat(p(10).getCurrentCount()).isZero();

        List<ChallengeUpdateResponse> third = submit(3, "함수", false);
        assertThat(third).hasSize(1);
        assertThat(fake.units(10)).containsExactly("D:" + TODAY);

        assertThat(submit(4, "함수", true)).isEmpty();          // 같은 날 더 풀어도 추가 인정 없음
        assertThat(p(10).getCurrentCount()).isEqualTo(1);
    }

    // T-P8
    @Test
    void STUDY_DAYS_는_KST_자정에서_날짜가_나뉜다() {
        fake.challenge(1, "STUDY_DAYS", "전체", 14, 2, TODAY.minusDays(5), TODAY.plusDays(10));
        fake.join(10, fake.challenges.get(1L), ME, JOINED);

        clock.set(TODAY.atTime(23, 59, 58));
        submit(1, "기하", true);
        clock.set(TODAY.atTime(23, 59, 59));
        assertThat(submit(2, "기하", true)).hasSize(1);
        clock.set(TODAY.plusDays(1).atStartOfDay());
        assertThat(submit(3, "기하", true)).isEmpty();          // 새 날의 첫 문제: 1개뿐
        clock.set(TODAY.plusDays(1).atTime(0, 0, 1));
        assertThat(submit(4, "기하", true)).hasSize(1);

        assertThat(fake.units(10)).containsExactly("D:" + TODAY, "D:" + TODAY.plusDays(1));
        assertThat(p(10).getCurrentCount()).isEqualTo(2);
    }

    // T-P9 · T-P10 (원장 단위로도 두 번 세지 않는다) · T-P11
    @Test
    void 쌍둥이_극복은_WRONG_RESOLVE_와_SOLVE_COUNT_에_각각_한_번() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 100), ME, JOINED);
        fake.join(30, ongoing(3, "WRONG_RESOLVE", "전체", 21), ME, JOINED);

        // 쌍둥이 문제 제출 → SOLVE_COUNT 만 (WRONG_RESOLVE 는 제출로 오르지 않는다)
        assertThat(submit(55, "기하", true)).extracting(ChallengeUpdateResponse::challengeId).containsExactly(1L);
        // 극복 반영 → WRONG_RESOLVE 만 (원래 오답의 영역)
        List<ChallengeUpdateResponse> resolved = service.onWrongNoteResolved(ME, 900L, "함수");
        assertThat(resolved).extracting(ChallengeUpdateResponse::challengeId).containsExactly(3L);
        assertThat(fake.units(30)).containsExactly("W:900");
        assertThat(p(10).getCurrentCount()).isEqualTo(1);       // P2 의 +2 재발 없음
        assertThat(p(30).getCurrentCount()).isEqualTo(1);

        assertThat(service.onWrongNoteResolved(ME, 900L, "함수")).isEmpty();
        assertThat(p(30).getCurrentCount()).isEqualTo(1);
    }

    @Test
    void WRONG_RESOLVE_영역은_원래_오답_문제_영역으로_판정한다() {
        fake.join(30, ongoing(3, "WRONG_RESOLVE", "기하", 21), ME, JOINED);
        assertThat(service.onWrongNoteResolved(ME, 1L, "함수")).isEmpty();
        assertThat(service.onWrongNoteResolved(ME, 2L, "기하")).hasSize(1);
    }

    // T-P12
    @Test
    void 대상_영역_밖_문제는_아무것도_오르지_않는다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "기하", 20), ME, JOINED);
        fake.join(20, ongoing(2, "STUDY_DAYS", "기하", 5), ME, JOINED);
        assertThat(submit(1, "함수", true)).isEmpty();
        assertThat(submit(2, "함수", true)).isEmpty();
        assertThat(submit(3, "함수", true)).isEmpty();
        assertThat(fake.ledger).isEmpty();
        assertThat(submit(4, "기하", true)).extracting(ChallengeUpdateResponse::challengeId).containsExactly(1L);
    }

    // T-P14
    @Test
    void 같은_유형_챌린지_두_개에_모두_반영된다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 100), ME, JOINED);
        fake.join(20, ongoing(2, "SOLVE_COUNT", "기하", 30), ME, JOINED);
        assertThat(submit(9, "기하", false)).extracting(ChallengeUpdateResponse::challengeId).containsExactly(1L, 2L);
    }

    // T-P15 · T-P16
    @Test
    void 목표에_닿으면_COMPLETED_completed_at_보상_훅_한_번_이후_상한_유지() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 2), ME, JOINED);
        submit(1, "기하", true);
        List<ChallengeUpdateResponse> last = submit(2, "기하", true);

        assertThat(last.get(0).newlyCompleted()).isTrue();
        assertThat(last.get(0).progressRate()).isEqualByComparingTo("100.00");
        assertThat(p(10).getStatus()).isEqualTo("COMPLETED");
        assertThat(p(10).getCompletedAt()).isEqualTo(NOON);
        ArgumentCaptor<ChallengeCompletion> completion = ArgumentCaptor.forClass(ChallengeCompletion.class);
        verify(reward, times(1)).onChallengeCompleted(completion.capture());
        assertThat(completion.getValue().participantId()).isEqualTo(10L);
        assertThat(completion.getValue().memberId()).isEqualTo(ME);

        assertThat(submit(3, "기하", true)).isEmpty();
        assertThat(p(10).getCurrentCount()).isEqualTo(2);
        verify(reward, times(1)).onChallengeCompleted(any());
    }

    // T-P18 · T-P19 · T-P25
    @Test
    void 시작_전_종료_후_취소_중에는_반영하지_않는다() {
        fake.join(10, fake.challenge(1, "SOLVE_COUNT", "전체", 10, null, TODAY.plusDays(1), TODAY.plusDays(9)),
                ME, JOINED);
        fake.join(20, fake.challenge(2, "SOLVE_COUNT", "전체", 10, null, TODAY.minusDays(9), TODAY.minusDays(1)),
                ME, JOINED);
        ChallengeParticipant dropped = fake.join(30, ongoing(3, "SOLVE_COUNT", "전체", 10), ME, JOINED);
        dropped.setStatus("DROPPED");

        assertThat(submit(1, "기하", true)).isEmpty();
        assertThat(fake.ledger).isEmpty();
        assertThat(fake.calls).doesNotContain("insertProgressIgnore");
    }

    // ------------------------------------------------------------ 재동기화 (ChallengeService.syncProgress 경유)

    private ChallengeService syncService(ChallengeMapper challengeMapper) {
        return new ChallengeService(challengeMapper, service, mock(MemberService.class), clock);
    }

    private ChallengeMapper mapperFor(Challenge challenge, long participantId) {
        ChallengeMapper challengeMapper = mock(ChallengeMapper.class);
        when(challengeMapper.lockForShare(challenge.getChallengeId())).thenReturn(challenge);
        when(challengeMapper.lockParticipant(challenge.getChallengeId(), ME))
                .thenAnswer(inv -> FakeProgressMapper.copy(p(participantId)));
        return challengeMapper;
    }

    // T-S1 · T-S2 · T-S3
    @Test
    void 재동기화는_빠진_단위만_채우고_여러_번_불러도_같다() {
        Challenge c = ongoing(1, "SOLVE_COUNT", "전체", 100);
        fake.join(10, c, ME, JOINED);
        submit(1, "기하", true);                                  // 실시간 반영됨
        fake.solve(ME, 2, "함수", false, NOON.minusHours(1));     // 반영이 빠진 기록 (원장 누락)
        fake.solve(ME, 2, "함수", true, NOON.minusMinutes(30));   // 같은 문제 반복
        ChallengeService challengeService = syncService(mapperFor(c, 10));

        ChallengeProgressResponse first = challengeService.syncProgress(ME, 1L);
        assertThat(first.addedCount()).isEqualTo(1);
        assertThat(first.currentCount()).isEqualTo(2);
        assertThat(first.progressRate()).isEqualByComparingTo("2.00");
        assertThat(first.status()).isEqualTo("IN_PROGRESS");
        assertThat(first.displayStatus()).isEqualTo("IN_PROGRESS");

        ChallengeProgressResponse second = challengeService.syncProgress(ME, 1L);
        assertThat(second.addedCount()).isZero();
        assertThat(second.currentCount()).isEqualTo(2);
        assertThat(fake.units(10)).containsExactlyInAnyOrder("P:1", "P:2");
    }

    // T-S4 · T-P24
    @Test
    void 재동기화는_참여_전과_취소_기간_기록을_넣지_않는다() {
        Challenge c = ongoing(1, "CORRECT_COUNT", "전체", 100);
        fake.solve(ME, 1, "기하", true, TODAY.minusDays(4).atTime(10, 0));   // 참여 전
        ChallengeParticipant mine = fake.join(10, c, ME, TODAY.minusDays(3).atTime(9, 0));
        fake.solve(ME, 2, "기하", true, TODAY.minusDays(3).atTime(10, 0));   // 참여 중
        fake.solve(ME, 3, "기하", true, TODAY.minusDays(2).atTime(10, 0));   // 취소 중
        mine.setCountingSince(TODAY.minusDays(1).atTime(9, 0));              // 재참여 (counting_since 갱신)
        fake.insertProgressIgnore(10L, "P:2", TODAY.minusDays(3), 2L);        // 첫 참여 때 실시간 반영분
        mine.setCurrentCount(1);
        fake.solve(ME, 4, "기하", false, TODAY.minusDays(1).atTime(10, 0));  // 재참여 뒤 오답
        fake.solve(ME, 5, "기하", true, TODAY.minusDays(1).atTime(11, 0));   // 재참여 뒤 정답

        ChallengeProgressResponse result = syncService(mapperFor(c, 10)).syncProgress(ME, 1L);
        assertThat(fake.units(10)).containsExactly("P:2", "P:5");
        assertThat(result.currentCount()).isEqualTo(2);
        assertThat(result.addedCount()).isEqualTo(1);
    }

    @Test
    void STUDY_DAYS_재동기화는_counting_since_이후만_날짜별로_센다() {
        Challenge c = fake.challenge(1, "STUDY_DAYS", "전체", 10, 2, TODAY.minusDays(5), TODAY.plusDays(5));
        fake.join(10, c, ME, TODAY.minusDays(2).atTime(12, 0));
        fake.solve(ME, 1, "기하", true, TODAY.minusDays(2).atTime(11, 0));  // 참여 전 (같은 날)
        fake.solve(ME, 2, "기하", true, TODAY.minusDays(2).atTime(13, 0));
        fake.solve(ME, 3, "기하", true, TODAY.minusDays(1).atTime(9, 0));
        fake.solve(ME, 4, "기하", true, TODAY.minusDays(1).atTime(9, 5));

        ChallengeProgressResponse result = syncService(mapperFor(c, 10)).syncProgress(ME, 1L);
        assertThat(fake.units(10)).containsExactly("D:" + TODAY.minusDays(1));
        assertThat(result.currentCount()).isEqualTo(1);
    }

    // T-S5 · T-L6 (레거시 L:n 원장)
    @Test
    void 레거시_진행도는_재동기화해도_줄지_않는다() {
        Challenge c = ongoing(1, "SOLVE_COUNT", "전체", 21);
        ChallengeParticipant legacy = fake.join(10, c, ME, JOINED);
        LinkedHashMap<String, ProgressUnit> rows = new LinkedHashMap<>();
        for (int i = 1; i <= 8; i++) {
            rows.put("L:" + i, new ProgressUnit("L:" + i, null, null));
        }
        fake.ledger.put(10L, rows);
        legacy.setCurrentCount(8);
        legacy.setProgressRate(ChallengeParticipant.progressRate(8, 21));

        ChallengeProgressResponse result = syncService(mapperFor(c, 10)).syncProgress(ME, 1L);
        assertThat(result.currentCount()).isEqualTo(8);
        assertThat(result.progressRate()).isEqualByComparingTo("38.10");
        assertThat(fake.calls).doesNotContain("updateProgress");
    }

    // T-S6
    @Test
    void WRONG_RESOLVE_는_백필하지_않고_원장_수만_다시_센다() {
        Challenge c = ongoing(3, "WRONG_RESOLVE", "전체", 21);
        fake.join(30, c, ME, JOINED);
        fake.solve(ME, 1, "기하", true, NOON.minusHours(1));
        fake.insertProgressIgnore(30L, "W:5", TODAY, 5L);   // 실시간 반영은 됐는데 count 반영이 빠진 상태

        ChallengeProgressResponse result = syncService(mapperFor(c, 30)).syncProgress(ME, 3L);
        assertThat(result.currentCount()).isEqualTo(1);
        assertThat(result.addedCount()).isZero();
        assertThat(fake.calls).doesNotContain("findProblemUnits", "findDayUnits", "insertProgressUnitsIgnore");
    }

    // T-S7
    @Test
    void 재동기화_규칙표_미참여_404_취소_409_완주_그대로() {
        Challenge c = ongoing(1, "SOLVE_COUNT", "전체", 2);
        ChallengeMapper challengeMapper = mock(ChallengeMapper.class);
        when(challengeMapper.lockForShare(1L)).thenReturn(c);
        ChallengeService challengeService = syncService(challengeMapper);
        assertThat(codeOf(() -> challengeService.syncProgress(ME, 1L)))
                .isEqualTo(ErrorCode.CHALLENGE_PARTICIPANT_NOT_FOUND);
        assertThat(codeOf(() -> challengeService.syncProgress(ME, 2L))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);

        ChallengeParticipant mine = fake.join(10, c, ME, JOINED);
        when(challengeMapper.lockParticipant(1L, ME)).thenAnswer(inv -> FakeProgressMapper.copy(p(10)));
        mine.setStatus("DROPPED");
        assertThat(codeOf(() -> challengeService.syncProgress(ME, 1L)))
                .isEqualTo(ErrorCode.CHALLENGE_NOT_IN_PROGRESS);

        mine.setStatus("COMPLETED");
        mine.setCurrentCount(2);
        mine.setCompletedAt(JOINED);
        ChallengeProgressResponse done = challengeService.syncProgress(ME, 1L);
        assertThat(done.status()).isEqualTo("COMPLETED");
        assertThat(done.addedCount()).isZero();
        assertThat(done.newlyCompleted()).isFalse();
        assertThat(fake.calls).isEmpty();
    }

    // T-S9 · T-P19 (끝난 챌린지도 기간 안 기록은 맞춘다, 표시는 FAILED)
    @Test
    void 재동기화로_완주하면_보상_훅은_한_번만() {
        Challenge c = ongoing(1, "SOLVE_COUNT", "전체", 2);
        fake.join(10, c, ME, JOINED);
        fake.solve(ME, 1, "기하", true, NOON.minusHours(2));
        fake.solve(ME, 2, "기하", true, NOON.minusHours(1));
        ChallengeService challengeService = syncService(mapperFor(c, 10));

        ChallengeProgressResponse first = challengeService.syncProgress(ME, 1L);
        assertThat(first.newlyCompleted()).isTrue();
        assertThat(first.status()).isEqualTo("COMPLETED");
        assertThat(first.completedAt()).isEqualTo(NOON);
        ChallengeProgressResponse second = challengeService.syncProgress(ME, 1L);
        assertThat(second.newlyCompleted()).isFalse();
        assertThat(second.currentCount()).isEqualTo(2);
        verify(reward, times(1)).onChallengeCompleted(any());
    }

    @Test
    void 끝난_챌린지_재동기화는_기간_안_기록만_넣고_FAILED_로_보여준다() {
        Challenge c = fake.challenge(1, "SOLVE_COUNT", "전체", 10, null, TODAY.minusDays(9), TODAY.minusDays(1));
        fake.join(10, c, ME, TODAY.minusDays(9).atStartOfDay());
        fake.solve(ME, 1, "기하", true, TODAY.minusDays(2).atTime(10, 0));
        fake.solve(ME, 2, "기하", true, TODAY.atTime(9, 0));              // 종료 후

        ChallengeProgressResponse result = syncService(mapperFor(c, 10)).syncProgress(ME, 1L);
        assertThat(fake.units(10)).containsExactly("P:1");
        assertThat(result.displayStatus()).isEqualTo("FAILED");
        verify(reward, never()).onChallengeCompleted(any());
    }

    // T-G2: 브론즈 기준을 넘으면 등급 기록 1행 · newTier · 등급 훅 1번
    @Test
    void 브론즈_기준을_넘으면_등급이_기록되고_훅이_한_번() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 4), ME, JOINED);
        List<ChallengeUpdateResponse> first = submit(1, "기하", true);

        assertThat(first.get(0).tier()).isEqualTo("BRONZE");
        assertThat(first.get(0).newTier()).isEqualTo("BRONZE");
        assertThat(fake.tiers(10)).containsExactly("BRONZE");
        assertThat(fake.tierLog.get(10L).get("BRONZE")).isEqualTo(NOON);
        ArgumentCaptor<ChallengeTierReached> reached = ArgumentCaptor.forClass(ChallengeTierReached.class);
        verify(reward, times(1)).onTierReached(reached.capture());
        assertThat(reached.getValue().tier()).isEqualTo("BRONZE");
        assertThat(reached.getValue().participantId()).isEqualTo(10L);
        // 잠금 순서: … 원장 → 진행도 → 등급 기록
        assertThat(fake.calls).containsExactly("lockActiveChallenges", "lockMyParticipations",
                "insertProgressIgnore", "updateProgress", "insertTierIgnore");

        // 같은 문제 다시 → 변화 없음, 다음 단계 실버
        assertThat(submit(1, "기하", true)).isEmpty();
        List<ChallengeUpdateResponse> second = submit(2, "기하", true);
        assertThat(second.get(0).tier()).isEqualTo("SILVER");
        assertThat(second.get(0).newTier()).isEqualTo("SILVER");
        verify(reward, times(2)).onTierReached(any());
    }

    // T-G2: 기준 사이에서는 등급 기록 · 훅이 없다
    @Test
    void 기준_사이에서는_newTier_가_없다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 21), ME, JOINED);
        List<ChallengeUpdateResponse> first = submit(1, "기하", true);
        assertThat(first.get(0).tier()).isNull();
        assertThat(first.get(0).newTier()).isNull();
        assertThat(fake.calls).doesNotContain("insertTierIgnore");
        verify(reward, never()).onTierReached(any());
    }

    // T-G4: 마스터 = 완주. 완주 훅 1번 + 마스터 등급 훅 1번
    @Test
    void 마스터는_완주와_함께_기록된다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 2), ME, JOINED);
        submit(1, "기하", true);
        List<ChallengeUpdateResponse> last = submit(2, "기하", true);

        assertThat(last.get(0).newlyCompleted()).isTrue();
        assertThat(last.get(0).tier()).isEqualTo("MASTER");
        assertThat(last.get(0).newTier()).isEqualTo("MASTER");
        assertThat(fake.tiers(10)).containsExactly("SILVER", "MASTER");
        verify(reward, times(1)).onChallengeCompleted(any());
        verify(reward, times(2)).onTierReached(any());
    }

    // T-G3: 재동기화로 여러 단계를 한 번에 지나면 모두 기록, newTier 는 가장 높은 단계, 훅은 단계마다 1번
    @Test
    void 재동기화로_여러_단계를_지나면_모두_기록한다() {
        Challenge c = ongoing(1, "SOLVE_COUNT", "전체", 4);
        fake.join(10, c, ME, JOINED);
        fake.solve(ME, 1, "기하", true, NOON.minusHours(3));
        fake.solve(ME, 2, "기하", true, NOON.minusHours(2));
        fake.solve(ME, 3, "기하", true, NOON.minusHours(1));
        ChallengeService challengeService = syncService(mapperFor(c, 10));

        ChallengeProgressResponse first = challengeService.syncProgress(ME, 1L);
        assertThat(first.currentCount()).isEqualTo(3);
        assertThat(first.tier()).isEqualTo("GOLD");
        assertThat(first.newTier()).isEqualTo("GOLD");
        assertThat(fake.tiers(10)).containsExactly("BRONZE", "SILVER", "GOLD");
        verify(reward, times(3)).onTierReached(any());

        ChallengeProgressResponse second = challengeService.syncProgress(ME, 1L);
        assertThat(second.newTier()).isNull();
        assertThat(second.tier()).isEqualTo("GOLD");
        verify(reward, times(3)).onTierReached(any());
    }

    // T-G6 (서비스 쪽): 이미 기록된 단계(007 이관분)는 다시 알리지 않는다
    @Test
    void 이미_기록된_단계는_훅을_다시_부르지_않는다() {
        fake.join(10, ongoing(1, "SOLVE_COUNT", "전체", 4), ME, JOINED);
        fake.insertTierIgnore(10L, "BRONZE", null);
        fake.calls.clear();
        List<ChallengeUpdateResponse> first = submit(1, "기하", true);
        assertThat(first.get(0).tier()).isEqualTo("BRONZE");
        assertThat(first.get(0).newTier()).isNull();
        verify(reward, never()).onTierReached(any());
    }

    private Challenge streak(long id, int target, int dailyMin) {
        return fake.challenge(id, "STREAK_SOLVE", "전체", target, dailyMin, TODAY.minusDays(10), TODAY.plusDays(10));
    }

    private List<ChallengeUpdateResponse> submitAt(LocalDateTime at, long problemId) {
        clock.set(at);
        return submit(problemId, "기하", true);
    }

    // T-K1: 3일 연속 → 이틀 빠짐 → 2일. 진행 값(최장)은 3 유지
    @Test
    void 연속형은_최장_연속을_진행_값으로_쓰고_줄지_않는다() {
        fake.join(10, streak(1, 10, 1), ME, TODAY.minusDays(10).atStartOfDay());
        assertThat(submitAt(TODAY.minusDays(6).atTime(9, 0), 1).get(0).currentCount()).isEqualTo(1);
        assertThat(submitAt(TODAY.minusDays(5).atTime(9, 0), 2).get(0).currentCount()).isEqualTo(2);
        assertThat(submitAt(TODAY.minusDays(4).atTime(9, 0), 3).get(0).currentCount()).isEqualTo(3);
        // 끊긴 뒤 새 연속 1 · 2 → 최장 3 그대로라 진행 값이 오르지 않는다 (응답에도 없음)
        assertThat(submitAt(TODAY.minusDays(1).atTime(9, 0), 4)).isEmpty();
        assertThat(submitAt(TODAY.atTime(9, 0), 5)).isEmpty();
        assertThat(p(10).getCurrentCount()).isEqualTo(3);
        assertThat(fake.ledgerSize(10)).isEqualTo(5);
        // 빈 날(D-3 · D-2)이 채워지면 D-6 ~ 내일 8일 연속
        fake.ledger.get(10L).put("D:" + TODAY.minusDays(2), new ProgressUnit("D:" + TODAY.minusDays(2),
                TODAY.minusDays(2), null));
        fake.ledger.get(10L).put("D:" + TODAY.minusDays(3), new ProgressUnit("D:" + TODAY.minusDays(3),
                TODAY.minusDays(3), null));
        assertThat(submitAt(TODAY.plusDays(1).atTime(9, 0), 6).get(0).currentCount()).isEqualTo(8);
    }

    // T-K3: dailyMin 3 에서 2문제만 → 그날 단위 없음
    @Test
    void 연속형도_하루_기준을_못_채우면_세지_않는다() {
        fake.join(10, streak(1, 5, 3), ME, JOINED);
        assertThat(submitAt(NOON, 1)).isEmpty();
        assertThat(submitAt(NOON.plusMinutes(1), 2)).isEmpty();
        assertThat(fake.ledgerSize(10)).isZero();
        assertThat(submitAt(NOON.plusMinutes(2), 3).get(0).currentCount()).isEqualTo(1);
    }

    // T-K4: 같은 날 여러 번 → D: 1행, 값 1번만
    @Test
    void 연속형은_같은_날_여러_번_내도_한_번() {
        fake.join(10, streak(1, 5, 1), ME, JOINED);
        assertThat(submitAt(NOON, 1)).hasSize(1);
        assertThat(submitAt(NOON.plusMinutes(1), 2)).isEmpty();
        assertThat(fake.units(10)).containsExactly("D:" + TODAY);
        assertThat(p(10).getCurrentCount()).isEqualTo(1);
    }

    // T-K6: KST 자정 경계: 23:59 · 00:00 은 다른 날 → 2일 연속
    @Test
    void 연속형은_KST_자정으로_날을_나눈다() {
        fake.join(10, streak(1, 5, 1), ME, TODAY.minusDays(2).atStartOfDay());
        submitAt(TODAY.minusDays(1).atTime(23, 59), 1);
        List<ChallengeUpdateResponse> next = submitAt(TODAY.atStartOfDay(), 2);
        assertThat(fake.units(10)).containsExactly("D:" + TODAY.minusDays(1), "D:" + TODAY);
        assertThat(next.get(0).currentCount()).isEqualTo(2);
    }

    // T-K7: 재동기화는 원장 날짜에서 최장 연속을 다시 잰다 (값은 줄지 않음), 연속 목표 달성 시 완주
    @Test
    void 연속형_재동기화() {
        Challenge c = streak(1, 3, 1);
        fake.join(10, c, ME, TODAY.minusDays(10).atStartOfDay());
        fake.solve(ME, 1, "기하", true, TODAY.minusDays(5).atTime(10, 0));
        fake.solve(ME, 2, "기하", true, TODAY.minusDays(3).atTime(10, 0));
        fake.solve(ME, 3, "기하", true, TODAY.minusDays(2).atTime(10, 0));
        ChallengeService challengeService = syncService(mapperFor(c, 10));

        ChallengeProgressResponse first = challengeService.syncProgress(ME, 1L);
        assertThat(first.addedCount()).isEqualTo(3);
        assertThat(first.currentCount()).isEqualTo(2);

        fake.solve(ME, 4, "기하", true, TODAY.minusDays(1).atTime(10, 0));
        ChallengeProgressResponse second = challengeService.syncProgress(ME, 1L);
        assertThat(second.currentCount()).isEqualTo(3);
        assertThat(second.newlyCompleted()).isTrue();
        assertThat(second.tier()).isEqualTo("MASTER");
        verify(reward, times(1)).onChallengeCompleted(any());
    }

    private ErrorCode codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }
}
