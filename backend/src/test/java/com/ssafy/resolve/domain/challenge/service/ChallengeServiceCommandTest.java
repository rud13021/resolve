package com.ssafy.resolve.domain.challenge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeJoinResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeLeaveResponse;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/** F1312 삭제 · F1313 참여 · 재참여 · 취소 규칙표 (설계 §6) 와 잠금 순서 (§5-5). DB 없이 모킹한다. */
class ChallengeServiceCommandTest {

    private static final Long ME = 1L;
    private static final Long CREATOR = 2L;
    private static final Long CID = 5L;
    private static final LocalDate TODAY = ChallengeServiceQueryTest.TODAY;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);

    private ChallengeMapper mapper;
    private ChallengeService service;

    @BeforeEach
    void setUp() {
        mapper = mock(ChallengeMapper.class);
        service = new ChallengeService(mapper, mock(ChallengeProgressService.class), mock(MemberService.class),
                ChallengeServiceQueryTest.CLOCK);
    }

    private static Challenge challenge(LocalDate start, LocalDate end, Integer maxParticipants) {
        return Challenge.builder().challengeId(CID).creatorId(CREATOR).goalType("SOLVE_COUNT").category("전체")
                .targetCount(20).startDate(start).endDate(end).maxParticipants(maxParticipants).build();
    }

    private static Challenge ongoing() {
        return challenge(TODAY.minusDays(1), TODAY.plusDays(10), null);
    }

    private static ChallengeParticipant participant(String status, int count) {
        return ChallengeParticipant.builder().participantId(7L).challengeId(CID).memberId(ME).status(status)
                .currentCount(count).progressRate(ChallengeParticipant.progressRate(count, 20)).build();
    }

    private ErrorCode codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    @Test
    void 최초_참여는_새_행을_만들고_잠금은_challenge_다음_참여_행() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.insertParticipant(any())).thenAnswer(inv -> {
            ((ChallengeParticipant) inv.getArgument(0)).setParticipantId(11L);
            return 1;
        });
        ChallengeJoinResponse result = service.join(ME, CID);

        assertThat(result.rejoined()).isFalse();
        assertThat(result.participantId()).isEqualTo(11L);
        assertThat(result.status()).isEqualTo("IN_PROGRESS");
        assertThat(result.progressRate()).isEqualByComparingTo("0.00");
        ArgumentCaptor<ChallengeParticipant> captor = ArgumentCaptor.forClass(ChallengeParticipant.class);
        InOrder order = inOrder(mapper);
        order.verify(mapper).lockForUpdate(CID);
        order.verify(mapper).lockParticipant(CID, ME);
        order.verify(mapper).insertParticipant(captor.capture());
        assertThat(captor.getValue().getJoinedAt()).isEqualTo(NOW);
        assertThat(captor.getValue().getCountingSince()).isEqualTo(NOW);
    }

    // T-J2
    @Test
    void 이미_참여_중이거나_완주했으면_409() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("IN_PROGRESS", 3));
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.ALREADY_JOINED_CHALLENGE);
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("COMPLETED", 20));
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.ALREADY_JOINED_CHALLENGE);
    }

    // T-J3
    @Test
    void 끝난_챌린지는_참여도_재참여도_409() {
        when(mapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.minusDays(10), TODAY.minusDays(1), null));
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_ENDED);
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("DROPPED", 3));
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_ENDED);
        verify(mapper, never()).rejoinParticipant(anyLong(), any());
    }

    // T-J4
    @Test
    void 정원이_차면_참여와_재참여_모두_409() {
        when(mapper.lockForUpdate(CID)).thenReturn(challenge(TODAY, TODAY.plusDays(3), 2));
        when(mapper.countSeatsForShare(CID)).thenReturn(2);
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_FULL);
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("DROPPED", 3));
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_FULL);
        when(mapper.countSeatsForShare(CID)).thenReturn(1);
        assertThat(service.join(ME, CID).rejoined()).isTrue();
    }

    @Test
    void 예정_챌린지에도_참여할_수_있다() {
        when(mapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.plusDays(3), TODAY.plusDays(10), null));
        assertThat(service.join(ME, CID).status()).isEqualTo("IN_PROGRESS");
    }

    // T-J5
    @Test
    void 취소_후_재참여는_같은_행을_되살리고_진행도를_유지한다() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("DROPPED", 6));
        ChallengeJoinResponse result = service.join(ME, CID);

        assertThat(result.rejoined()).isTrue();
        assertThat(result.participantId()).isEqualTo(7L);
        assertThat(result.currentCount()).isEqualTo(6);
        assertThat(result.progressRate()).isEqualByComparingTo(new BigDecimal("30.00"));
        verify(mapper).rejoinParticipant(7L, NOW);
        verify(mapper, never()).insertParticipant(any());
    }

    // T-J8 (참여 상한 11번째)
    @Test
    void 동시_참여_상한_10개() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.countActiveJoins(ME, TODAY)).thenReturn(10);
        assertThat(codeOf(() -> service.join(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_JOIN_LIMIT_EXCEEDED);
    }

    @Test
    void 없는_챌린지_참여는_404() {
        assertThat(codeOf(() -> service.join(ME, 99L))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);
    }

    @Test
    void 취소는_DROPPED_로_바꾸고_진행도를_남긴다_잠금은_challenge_공유_다음_참여_행() {
        when(mapper.lockForShare(CID)).thenReturn(ongoing());
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("IN_PROGRESS", 4));
        ChallengeLeaveResponse result = service.leave(ME, CID);

        assertThat(result.status()).isEqualTo("DROPPED");
        assertThat(result.currentCount()).isEqualTo(4);
        InOrder order = inOrder(mapper);
        order.verify(mapper).lockForShare(CID);
        order.verify(mapper).lockParticipant(CID, ME);
        order.verify(mapper).dropParticipant(7L, NOW);
    }

    // T-J6 · T-J7
    @Test
    void 취소_규칙표() {
        when(mapper.lockForShare(CID)).thenReturn(ongoing());
        assertThat(codeOf(() -> service.leave(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_PARTICIPANT_NOT_FOUND);
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("COMPLETED", 20));
        assertThat(codeOf(() -> service.leave(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_ALREADY_COMPLETED);
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("DROPPED", 2));
        assertThat(codeOf(() -> service.leave(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_NOT_IN_PROGRESS);
        when(mapper.lockForShare(CID)).thenReturn(challenge(TODAY.minusDays(9), TODAY.minusDays(1), null));
        when(mapper.lockParticipant(CID, ME)).thenReturn(participant("IN_PROGRESS", 2));
        assertThat(codeOf(() -> service.leave(ME, CID))).isEqualTo(ErrorCode.CHALLENGE_ENDED);
        verify(mapper, never()).dropParticipant(anyLong(), any());
        assertThat(codeOf(() -> service.leave(ME, 99L))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);
    }

    @Test
    void 개설자도_취소할_수_있다() {
        when(mapper.lockForShare(CID)).thenReturn(ongoing());
        ChallengeParticipant creatorRow = participant("IN_PROGRESS", 0);
        creatorRow.setMemberId(CREATOR);
        when(mapper.lockParticipant(CID, CREATOR)).thenReturn(creatorRow);
        assertThat(service.leave(CREATOR, CID).status()).isEqualTo("DROPPED");
    }

    // T-D1
    @Test
    void 개설자가_아니면_삭제_403() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        assertThat(codeOf(() -> service.deleteChallenge(ME, CID))).isEqualTo(ErrorCode.NOT_CHALLENGE_CREATOR);
        verify(mapper, never()).countOtherContributorsForUpdate(anyLong(), anyLong());
        verify(mapper, never()).deleteChallenge(anyLong());
    }

    // T-D2 · T-D5 (개설자 본인 기여는 세지 않는다: 쿼리가 member_id <> creatorId)
    @Test
    void 다른_참여자_기여가_없으면_삭제_잠금은_challenge_다음_참여_행() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.countOtherContributorsForUpdate(CID, CREATOR)).thenReturn(0);
        service.deleteChallenge(CREATOR, CID);
        InOrder order = inOrder(mapper);
        order.verify(mapper).lockForUpdate(CID);
        order.verify(mapper).countOtherContributorsForUpdate(CID, CREATOR);
        order.verify(mapper).deleteChallenge(CID);
    }

    // T-D3 · T-D4 (DROPPED 기여도 쿼리가 센다: ChallengeMapperSqlTest)
    @Test
    void 다른_참여자_기여가_있으면_409_코드_노출() {
        when(mapper.lockForUpdate(CID)).thenReturn(ongoing());
        when(mapper.countOtherContributorsForUpdate(CID, CREATOR)).thenReturn(1);
        assertThat(codeOf(() -> service.deleteChallenge(CREATOR, CID)))
                .isEqualTo(ErrorCode.CHALLENGE_HAS_CONTRIBUTIONS);
        assertThat(ErrorCode.CHALLENGE_HAS_CONTRIBUTIONS.isCodeExposed()).isTrue();
        verify(mapper, never()).deleteChallenge(anyLong());
    }

    // T-D7
    @Test
    void 없는_챌린지_삭제는_404() {
        assertThat(codeOf(() -> service.deleteChallenge(CREATOR, 99L))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);
    }

    @Test
    void 공식_개설은_상한을_보지_않고_관리자는_참여하지_않는다() {
        when(mapper.findProblemCategories()).thenReturn(java.util.List.of("함수"));
        when(mapper.countOpenCreatedBy(ME, TODAY)).thenReturn(99);
        com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest request =
                new com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest("공식 챌린지", null, "함수", 10, null,
                        TODAY, TODAY.plusDays(6), null, null, null);

        service.createOfficialChallenge(ME, request);

        ArgumentCaptor<Challenge> captor = ArgumentCaptor.forClass(Challenge.class);
        verify(mapper).insertChallenge(captor.capture());
        assertThat(captor.getValue().isOfficial()).isTrue();
        assertThat(captor.getValue().getCreatorId()).isEqualTo(ME);
        verify(mapper, never()).insertParticipant(any());
        verify(mapper, never()).countOpenCreatedBy(any(), any());
    }

    @Test
    void 공식_개설도_입력_검증은_일반_개설과_같다() {
        com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest request =
                new com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest("공식", null, null, 10, null,
                        TODAY.minusDays(1), TODAY.plusDays(6), null, null, null);
        assertThat(codeOf(() -> service.createOfficialChallenge(ME, request)))
                .isEqualTo(ErrorCode.INVALID_CHALLENGE_PERIOD);
        verify(mapper, never()).insertChallenge(any());
    }
}
