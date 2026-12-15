package com.ssafy.resolve.domain.challenge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.dto.ChallengeDetailResponse;
import com.ssafy.resolve.domain.challenge.dto.MyParticipationResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengeRow;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSearchCondition;
import com.ssafy.resolve.domain.challenge.dto.ChallengeSummaryResponse;
import com.ssafy.resolve.domain.challenge.dto.RankingRow;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** F1312 개설 · 목록 · 상세 (설계 §4-3, §4-4). DB 없이 모킹하고, 시각은 KST 로 고정한다. */
class ChallengeServiceQueryTest {

    private static final Long ME = 1L;
    /** KST 2026-12-14 10:00 (UTC 01:00). 시스템 기본 시간대가 UTC 여도 KST 날짜를 써야 한다. */
    static final Clock CLOCK = Clock.fixed(
            ZonedDateTime.of(2026, 12, 14, 10, 0, 0, 0, ChallengeTime.KST).toInstant(), java.time.ZoneOffset.UTC);
    static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    private ChallengeMapper mapper;
    private MemberService memberService;
    private ChallengeService service;

    @BeforeEach
    void setUp() {
        mapper = mock(ChallengeMapper.class);
        memberService = mock(MemberService.class);
        service = new ChallengeService(mapper, mock(ChallengeProgressService.class), memberService, CLOCK);
        when(mapper.findProblemCategories()).thenReturn(List.of("기하", "함수", "확률과 통계"));
    }

    private static ChallengeCreateRequest request(String goalType, String category, int target,
                                                  LocalDate start, LocalDate end) {
        return new ChallengeCreateRequest("매일 꾸준히", "설명", category, target, null, start, end,
                goalType, null, null);
    }

    private ErrorCode codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    private String fieldOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getField();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    // T-J1
    @Test
    void 개설하면_개설자가_IN_PROGRESS_로_자동_참여한다() {
        when(mapper.insertChallenge(any())).thenAnswer(inv -> {
            ((Challenge) inv.getArgument(0)).setChallengeId(9L);
            return 1;
        });
        Long id = service.createChallenge(ME, request(null, null, 30, TODAY, TODAY.plusDays(13)));

        assertThat(id).isEqualTo(9L);
        ArgumentCaptor<Challenge> challenge = ArgumentCaptor.forClass(Challenge.class);
        verify(mapper).insertChallenge(challenge.capture());
        assertThat(challenge.getValue().getGoalType()).isEqualTo("SOLVE_COUNT");
        assertThat(challenge.getValue().getCategory()).isEqualTo("전체");
        assertThat(challenge.getValue().getDailyMin()).isNull();
        assertThat(challenge.getValue().isOfficial()).isFalse();
        ArgumentCaptor<ChallengeParticipant> participant = ArgumentCaptor.forClass(ChallengeParticipant.class);
        verify(mapper).insertParticipant(participant.capture());
        assertThat(participant.getValue().getChallengeId()).isEqualTo(9L);
        assertThat(participant.getValue().getMemberId()).isEqualTo(ME);
        assertThat(participant.getValue().getJoinedAt()).isEqualTo(LocalDateTime.of(2026, 12, 14, 10, 0));
        assertThat(participant.getValue().getCountingSince()).isEqualTo(participant.getValue().getJoinedAt());
        verify(memberService).getActiveMember(ME);
    }

    // T-FB3-2: 프론트 추천 템플릿 6개 (frontend/src/utils/challengeTemplates.js, 설계 §15-4) 를 그대로 보내면 모두 개설된다.
    // 시작일은 오늘(Q35), 종료일은 오늘 + days - 1. 템플릿을 바꾸면 여기도 함께 고친다.
    @Test
    void 추천_템플릿은_모두_서버_검증을_통과한다() {
        record Template(String title, String description, String goalType, String category, int target,
                        Integer dailyMin, int days) {
        }
        List<Template> templates = List.of(
                new Template("7일 연속 문제 풀기", "하루 한 문제라도 7일 동안 이어 가요.", "STREAK_SOLVE", "전체", 7, 1, 7),
                new Template("오답 5개 졸업하기", "오답노트에서 쌍둥이 문제로 5개를 극복해요.", "WRONG_RESOLVE", "전체", 5, null, 14),
                new Template("확률과 통계 20문항 풀기", "확률과 통계 문제 20개를 풀어 봐요.", "SOLVE_COUNT", "확률과 통계", 20, null, 14),
                new Template("매일 3문제 2주 출석", "하루에 서로 다른 문제 3개 이상 풀면 출석이에요.", "STUDY_DAYS", "전체", 14, 3, 14),
                new Template("기하 정답 10개 모으기", "기하 문제를 10개 맞혀 봐요.", "CORRECT_COUNT", "기하", 10, null, 14),
                new Template("한 달 100문제 도전", "30일 동안 서로 다른 문제 100개를 풀어요.", "SOLVE_COUNT", "전체", 100, null, 30));
        when(mapper.insertChallenge(any())).thenAnswer(inv -> {
            ((Challenge) inv.getArgument(0)).setChallengeId(9L);
            return 1;
        });

        for (Template t : templates) {
            assertThat(t.title().length()).as(t.title()).isBetween(2, 60);
            Long id = service.createChallenge(ME, new ChallengeCreateRequest(t.title(), t.description(), t.category(),
                    t.target(), null, TODAY, TODAY.plusDays(t.days() - 1), t.goalType(), t.dailyMin(), null));
            assertThat(id).as(t.title()).isEqualTo(9L);
        }
        verify(mapper, times(templates.size())).insertChallenge(any());
    }

    @Test
    void 개설_입력_검증표() {
        LocalDate end = TODAY.plusDays(9);
        assertThat(fieldOf(() -> service.createChallenge(ME,
                new ChallengeCreateRequest(" 가 ", null, null, 5, null, TODAY, end, null, null, null))))
                .isEqualTo("title");
        assertThat(fieldOf(() -> service.createChallenge(ME, request("오답격파", null, 5, TODAY, end))))
                .isEqualTo("goalType");
        assertThat(codeOf(() -> service.createChallenge(ME, request(null, "오답격파", 5, TODAY, end))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_CATEGORY);
        assertThat(fieldOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY.minusDays(1), end))))
                .isEqualTo("startDate");
        assertThat(fieldOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY.plusDays(31),
                TODAY.plusDays(40))))).isEqualTo("startDate");
        assertThat(fieldOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY, TODAY.minusDays(1)))))
                .isEqualTo("endDate");
        assertThat(codeOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY, TODAY.plusDays(90)))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_PERIOD);
        // 목표 범위: SOLVE · CORRECT 500, WRONG_RESOLVE 200, STUDY_DAYS 기간 일수
        assertThat(codeOf(() -> service.createChallenge(ME, request("SOLVE_COUNT", null, 501, TODAY, end))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_TARGET);
        assertThat(codeOf(() -> service.createChallenge(ME, request("WRONG_RESOLVE", null, 201, TODAY, end))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_TARGET);
        assertThat(codeOf(() -> service.createChallenge(ME, request("STUDY_DAYS", null, 11, TODAY, end))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_TARGET);
        assertThat(codeOf(() -> service.createChallenge(ME, request("CORRECT_COUNT", null, 0, TODAY, end))))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_TARGET);
        assertThat(fieldOf(() -> service.createChallenge(ME, new ChallengeCreateRequest("출석 챌린지", null, null,
                5, null, TODAY, end, "STUDY_DAYS", 21, null)))).isEqualTo("dailyMin");
        assertThat(fieldOf(() -> service.createChallenge(ME, new ChallengeCreateRequest("정원 챌린지", null, null,
                5, null, TODAY, end, null, null, 1)))).isEqualTo("maxParticipants");
        assertThat(fieldOf(() -> service.createChallenge(ME, new ChallengeCreateRequest("이미지 챌린지", null, null,
                5, "javascript:alert(1)", TODAY, end, null, null, null)))).isEqualTo("imageUrl");
        verify(mapper, never()).insertChallenge(any());
    }

    @Test
    void STUDY_DAYS_는_하루_기준을_기본_1로_저장하고_다른_유형은_무시한다() {
        service.createChallenge(ME, request("STUDY_DAYS", "기하", 10, TODAY, TODAY.plusDays(9)));
        service.createChallenge(ME, new ChallengeCreateRequest("정답 챌린지", null, "전체", 10,
                "https://img.example/a.png", TODAY, TODAY.plusDays(9), "CORRECT_COUNT", 5, 30));
        ArgumentCaptor<Challenge> captor = ArgumentCaptor.forClass(Challenge.class);
        verify(mapper, times(2)).insertChallenge(captor.capture());
        assertThat(captor.getAllValues().get(0).getDailyMin()).isEqualTo(1);
        assertThat(captor.getAllValues().get(0).getCategory()).isEqualTo("기하");
        assertThat(captor.getAllValues().get(1).getDailyMin()).isNull();
        assertThat(captor.getAllValues().get(1).getMaxParticipants()).isEqualTo(30);
    }

    // T-J8 (개설 상한 4번째 · 참여 상한)
    @Test
    void 개설_상한과_참여_상한() {
        when(mapper.countOpenCreatedBy(ME, TODAY)).thenReturn(3);
        assertThat(codeOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY, TODAY))))
                .isEqualTo(ErrorCode.CHALLENGE_CREATE_LIMIT_EXCEEDED);
        when(mapper.countOpenCreatedBy(ME, TODAY)).thenReturn(2);
        when(mapper.countActiveJoins(ME, TODAY)).thenReturn(10);
        assertThat(codeOf(() -> service.createChallenge(ME, request(null, null, 5, TODAY, TODAY))))
                .isEqualTo(ErrorCode.CHALLENGE_JOIN_LIMIT_EXCEEDED);
        verify(mapper, never()).insertChallenge(any());
    }

    @Test
    void 탈퇴한_회원은_개설할_수_없다() {
        when(memberService.getActiveMember(ME)).thenThrow(new BusinessException(ErrorCode.INACTIVE_MEMBER));
        assertThatThrownBy(() -> service.createChallenge(ME, request(null, null, 5, TODAY, TODAY)))
                .isInstanceOf(BusinessException.class);
        verify(mapper, never()).insertChallenge(any());
    }

    private static ChallengeRow row(LocalDate start, LocalDate end) {
        ChallengeRow row = new ChallengeRow();
        row.setChallengeId(5L);
        row.setCreatorId(2L);
        row.setCreatorNickname("탈퇴한 회원");
        row.setCreatorWithdrawn(true);
        row.setTitle("기하 정답");
        row.setCategory("기하");
        row.setGoalType("CORRECT_COUNT");
        row.setTargetCount(20);
        row.setStartDate(start);
        row.setEndDate(end);
        row.setParticipantCount(3);
        return row;
    }

    // T-L1
    @Test
    void 목록_status_값_검증과_단계별_조건() {
        assertThat(fieldOf(() -> service.getChallenges("done", null, null, false, null, null, 0, 20)))
                .isEqualTo("status");
        assertThat(fieldOf(() -> service.getChallenges(null, null, "X", false, null, null, 0, 20)))
                .isEqualTo("goalType");
        assertThat(fieldOf(() -> service.getChallenges(null, null, null, true, "FAILED", ME, 0, 20)))
                .isEqualTo("myStatus");

        when(mapper.findAll(any())).thenReturn(List.of(
                row(TODAY.minusDays(2), TODAY.plusDays(16)),
                row(TODAY.plusDays(3), TODAY.plusDays(9)),
                row(TODAY.minusDays(40), TODAY.minusDays(10))));
        when(mapper.countAll(any())).thenReturn(3L);
        PageResponse<ChallengeSummaryResponse> page = service.getChallenges("ONGOING", " 기하 ", "CORRECT_COUNT",
                false, null, null, -1, 500);

        ArgumentCaptor<ChallengeSearchCondition> condition = ArgumentCaptor.forClass(ChallengeSearchCondition.class);
        verify(mapper).findAll(condition.capture());
        assertThat(condition.getValue().phase()).isEqualTo("ONGOING");
        assertThat(condition.getValue().today()).isEqualTo(TODAY);
        assertThat(condition.getValue().category()).isEqualTo("기하");
        assertThat(condition.getValue().joinedMemberId()).isNull();
        assertThat(condition.getValue().size()).isEqualTo(100);
        assertThat(condition.getValue().offset()).isZero();

        assertThat(page.content()).extracting(ChallengeSummaryResponse::status)
                .containsExactly("ongoing", "upcoming", "ended");
        assertThat(page.content()).extracting(ChallengeSummaryResponse::daysLeft).containsExactly(16L, 3L, 0L);
        assertThat(page.content().get(0).creator().withdrawn()).isTrue();
        assertThat(page.content().get(0).myParticipation()).isNull();
    }

    // T-L3
    @Test
    void 내_챌린지_필터는_로그인이_필요하다() {
        assertThat(codeOf(() -> service.getChallenges(null, null, null, true, null, null, 0, 20)))
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        assertThat(codeOf(() -> service.getChallenges(null, null, null, false, "COMPLETED", null, 0, 20)))
                .isEqualTo(ErrorCode.UNAUTHORIZED);

        service.getChallenges(null, null, null, true, "COMPLETED", ME, 0, 100);
        ArgumentCaptor<ChallengeSearchCondition> condition = ArgumentCaptor.forClass(ChallengeSearchCondition.class);
        verify(mapper).countAll(condition.capture());
        assertThat(condition.getValue().joinedMemberId()).isEqualTo(ME);
        assertThat(condition.getValue().myStatus()).isEqualTo("COMPLETED");
        assertThat(condition.getValue().phase()).isNull();
    }

    @Test
    void 목록의_내_진행은_끝난_IN_PROGRESS_를_FAILED_로_보여준다() {
        ChallengeRow ended = row(TODAY.minusDays(40), TODAY.minusDays(10));
        ended.setMyParticipantId(3L);
        ended.setMyStatus("IN_PROGRESS");
        ended.setMyCurrentCount(4);
        ended.setMyProgressRate(new BigDecimal("20.00"));
        when(mapper.findAll(any())).thenReturn(List.of(ended));
        ChallengeSummaryResponse summary = service.getChallenges(null, null, null, false, null, ME, 0, 20)
                .content().get(0);
        assertThat(summary.myParticipation().status()).isEqualTo("IN_PROGRESS");
        assertThat(summary.myParticipation().displayStatus()).isEqualTo("FAILED");
    }

    // T-L5
    @Test
    void 비로그인_상세는_내_참여가_없고_팔로우_표시는_false() {
        when(mapper.findDetail(5L, null)).thenReturn(row(TODAY, TODAY.plusDays(5)));
        RankingRow first = new RankingRow();
        first.setRank(1);
        first.setMemberId(3L);
        first.setNickname("수학좋아");
        first.setCurrentCount(7);
        first.setStatus("IN_PROGRESS");
        when(mapper.findRanking(5L, null, 50)).thenReturn(List.of(first));

        ChallengeDetailResponse detail = service.getChallenge(5L, null);
        assertThat(detail.myParticipation()).isNull();
        assertThat(detail.createdByMe()).isFalse();
        assertThat(detail.ranking()).hasSize(1);
        assertThat(detail.ranking().get(0).followedByMe()).isFalse();
        assertThat(detail.ranking().get(0).followsMe()).isFalse();
        assertThat(detail.ranking().get(0).displayStatus()).isEqualTo("IN_PROGRESS");
        verify(mapper, never()).findActivityDates(anyLong());
    }

    // T-L4 (랭킹 밖 내 순위) · T-L6 (레거시: 날짜 없는 원장은 activityDates 에 없고 currentCount 는 유지)
    @Test
    void 상세의_내_참여는_순위_활동일_오늘_반영_수를_담는다() {
        ChallengeRow mine = row(TODAY.minusDays(3), TODAY.plusDays(10));
        mine.setCreatorId(ME);
        mine.setMyParticipantId(1L);
        mine.setMyStatus("IN_PROGRESS");
        mine.setMyCurrentCount(8);
        mine.setMyProgressRate(new BigDecimal("40.00"));
        when(mapper.findDetail(5L, ME)).thenReturn(mine);
        when(mapper.findRanking(5L, ME, 50)).thenReturn(List.of());
        when(mapper.findRankOf(eq(5L), eq(8), isNull())).thenReturn(51);
        when(mapper.findActivityDates(1L)).thenReturn(List.of(TODAY.minusDays(1)));
        when(mapper.countUnitsOn(1L, TODAY)).thenReturn(0);
        when(mapper.countLegacyUnits(1L)).thenReturn(7);

        ChallengeDetailResponse detail = service.getChallenge(5L, ME);
        assertThat(detail.createdByMe()).isTrue();
        assertThat(detail.myParticipation().rank()).isEqualTo(51);
        assertThat(detail.myParticipation().currentCount()).isEqualTo(8);
        assertThat(detail.myParticipation().activityDates()).containsExactly(TODAY.minusDays(1));
        assertThat(detail.myParticipation().countedToday()).isZero();
        assertThat(detail.myParticipation().legacyCount()).isEqualTo(7);
    }

    // T-G5 · T-K2: 상세 등급 · 연속 표시 (연속형만 streak 필드, 끝난 챌린지는 등급 유지 · streakAlive false)
    @Test
    void 연속형_상세는_현재_최장_연속과_등급을_담는다() {
        ChallengeRow mine = row(TODAY.minusDays(10), TODAY.plusDays(10));
        mine.setGoalType("STREAK_SOLVE");
        mine.setTargetCount(7);
        mine.setMyParticipantId(1L);
        mine.setMyStatus("IN_PROGRESS");
        mine.setMyCurrentCount(3);
        when(mapper.findDetail(5L, ME)).thenReturn(mine);
        when(mapper.findActivityDates(1L)).thenReturn(List.of(TODAY.minusDays(6), TODAY.minusDays(5),
                TODAY.minusDays(4), TODAY.minusDays(2), TODAY.minusDays(1)));

        MyParticipationResponse my = service.getChallenge(5L, ME).myParticipation();
        assertThat(my.currentStreak()).isEqualTo(2);
        assertThat(my.bestStreak()).isEqualTo(3);
        assertThat(my.streakAlive()).isTrue();
        assertThat(my.tier()).isEqualTo("BRONZE");          // 7 의 25% → 2, 50% → 4

        ChallengeRow ended = row(TODAY.minusDays(10), TODAY.minusDays(1));
        ended.setGoalType("STREAK_SOLVE");
        ended.setTargetCount(7);
        ended.setMyParticipantId(1L);
        ended.setMyStatus("IN_PROGRESS");
        ended.setMyCurrentCount(3);
        when(mapper.findDetail(5L, ME)).thenReturn(ended);
        ChallengeDetailResponse endedDetail = service.getChallenge(5L, ME);
        assertThat(endedDetail.myParticipation().displayStatus()).isEqualTo("FAILED");
        assertThat(endedDetail.myParticipation().tier()).isEqualTo("BRONZE");
        assertThat(endedDetail.myParticipation().currentStreak()).isEqualTo(2);
        assertThat(endedDetail.myParticipation().streakAlive()).isFalse();
        assertThat(endedDetail.tierThresholds()).extracting(t -> t.count()).containsExactly(2, 4, 6, 7);
    }

    @Test
    void 수량형_상세는_연속_필드가_null() {
        ChallengeRow mine = row(TODAY, TODAY.plusDays(10));
        mine.setMyParticipantId(1L);
        mine.setMyStatus("IN_PROGRESS");
        mine.setMyCurrentCount(10);
        when(mapper.findDetail(5L, ME)).thenReturn(mine);
        MyParticipationResponse my = service.getChallenge(5L, ME).myParticipation();
        assertThat(my.currentStreak()).isNull();
        assertThat(my.streakAlive()).isNull();
        assertThat(my.tier()).isEqualTo("SILVER");          // 20 의 50% = 10
    }

    @Test
    void 취소한_참여는_순위가_없다() {
        ChallengeRow mine = row(TODAY, TODAY.plusDays(10));
        mine.setMyParticipantId(1L);
        mine.setMyStatus("DROPPED");
        mine.setMyCurrentCount(2);
        when(mapper.findDetail(5L, ME)).thenReturn(mine);
        ChallengeDetailResponse detail = service.getChallenge(5L, ME);
        assertThat(detail.myParticipation().rank()).isNull();
        assertThat(detail.myParticipation().displayStatus()).isEqualTo("DROPPED");
        verify(mapper, never()).findRankOf(anyLong(), anyInt(), any());
    }

    @Test
    void 없는_챌린지_상세는_404() {
        assertThat(codeOf(() -> service.getChallenge(99L, null))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);
    }
}
