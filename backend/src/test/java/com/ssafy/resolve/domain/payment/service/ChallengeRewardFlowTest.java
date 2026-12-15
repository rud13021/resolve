package com.ssafy.resolve.domain.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeParticipant;
import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeProgressMapper;
import com.ssafy.resolve.domain.challenge.service.ChallengeProgressService;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.payment.client.TossPaymentsClient;
import com.ssafy.resolve.domain.payment.dto.MemberMembership;
import com.ssafy.resolve.domain.payment.mapper.PaymentMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 문제 제출 · 오답 극복 · 3분 진단 → ChallengeProgressService → ChallengeAiCreditRewardPolicy → PaymentService
 * 전 구간 E2E 흐름(진행도 · 등급 승급 · 공식 챌린지 AI 크레딧 적립 · 어뷰징 차단) 통합 검증 테스트.
 */
class ChallengeRewardFlowTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-15T05:00:00Z"), KST);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Long MEMBER_ID = 100L;

    private ChallengeProgressMapper progressMapper;
    private PaymentMapper paymentMapper;
    private MemberMembership membership;
    private ChallengeProgressService progressService;

    @BeforeEach
    void setUp() {
        progressMapper = mock(ChallengeProgressMapper.class);
        paymentMapper = mock(PaymentMapper.class);

        membership = new MemberMembership();
        membership.setMemberId(MEMBER_ID);
        membership.setPlanType("FREE");
        membership.setAiCredits(0);
        membership.setDailyFreeUsed(0);

        when(paymentMapper.findMembershipForUpdate(MEMBER_ID)).thenReturn(membership);

        PaymentService paymentService = new PaymentService(
                paymentMapper, mock(MemberService.class), mock(TossPaymentsClient.class));
        ChallengeAiCreditRewardPolicy rewardPolicy = new ChallengeAiCreditRewardPolicy(paymentService);
        progressService = new ChallengeProgressService(progressMapper, rewardPolicy, FIXED_CLOCK);
    }

    @Test
    void 공식_챌린지_문제제출_GOLD_및_완주_연쇄흐름으로_총_3크레딧_적립() {
        Challenge official = buildChallenge(10L, "공식 4문제 챌린지", "SOLVE_COUNT", "전체", 4, true);
        ChallengeParticipant participant = buildParticipant(101L, 10L, 0);
        stubInMemoryChallengeFlow(official, participant);

        // 1번째 제출: BRONZE (보상 0)
        List<ChallengeUpdateResponse> u1 = progressService.onProblemSubmitted(MEMBER_ID, 1L, 201L, "문자와 식", true);
        assertThat(u1).hasSize(1);
        assertThat(u1.get(0).newTier()).isEqualTo("BRONZE");
        assertThat(membership.getAiCredits()).isEqualTo(0);

        // 2번째 제출: SILVER (보상 0)
        List<ChallengeUpdateResponse> u2 = progressService.onProblemSubmitted(MEMBER_ID, 2L, 202L, "문자와 식", true);
        assertThat(u2.get(0).newTier()).isEqualTo("SILVER");
        assertThat(membership.getAiCredits()).isEqualTo(0);

        // 같은 문제(202L) 중복 제출: 원장 차단 -> 진행도 · 크레딧 변동 없음
        List<ChallengeUpdateResponse> dup = progressService.onProblemSubmitted(MEMBER_ID, 3L, 202L, "문자와 식", true);
        assertThat(dup).isEmpty();
        assertThat(participant.getCurrentCount()).isEqualTo(2);
        assertThat(membership.getAiCredits()).isEqualTo(0);

        // 3번째 제출: GOLD 도달 -> AI 크레딧 +1
        List<ChallengeUpdateResponse> u3 = progressService.onProblemSubmitted(MEMBER_ID, 4L, 203L, "함수", true);
        assertThat(u3.get(0).newTier()).isEqualTo("GOLD");
        assertThat(u3.get(0).newlyCompleted()).isFalse();
        assertThat(membership.getAiCredits()).isEqualTo(1);

        // 4번째 제출: MASTER & 완주(COMPLETED) -> AI 크레딧 +2 (누적 3)
        List<ChallengeUpdateResponse> u4 = progressService.onProblemSubmitted(MEMBER_ID, 5L, 204L, "기하", false);
        assertThat(u4.get(0).newTier()).isEqualTo("MASTER");
        assertThat(u4.get(0).newlyCompleted()).isTrue();
        assertThat(participant.getStatus()).isEqualTo("COMPLETED");
        assertThat(membership.getAiCredits()).isEqualTo(3);

        // 완주 후 5번째 제출: 추가 적립 없음
        List<ChallengeUpdateResponse> u5 = progressService.onProblemSubmitted(MEMBER_ID, 6L, 205L, "기하", true);
        assertThat(u5).isEmpty();
        assertThat(membership.getAiCredits()).isEqualTo(3);
    }

    @Test
    void 공식_오답극복_챌린지_완주시_크레딧_적립() {
        Challenge officialWrong = buildChallenge(20L, "공식 오답 4개 졸업", "WRONG_RESOLVE", "확률과 통계", 4, true);
        ChallengeParticipant participant = buildParticipant(201L, 20L, 2);
        stubInMemoryChallengeFlow(officialWrong, participant);

        // 3번째 오답 극복 -> GOLD (+1)
        List<ChallengeUpdateResponse> u3 = progressService.onWrongNoteResolved(MEMBER_ID, 501L, "확률과 통계");
        assertThat(u3).hasSize(1);
        assertThat(u3.get(0).newTier()).isEqualTo("GOLD");
        assertThat(membership.getAiCredits()).isEqualTo(1);

        // 4번째 오답 극복 -> COMPLETED (+2, 누적 3)
        List<ChallengeUpdateResponse> u4 = progressService.onWrongNoteResolved(MEMBER_ID, 502L, "확률과 통계");
        assertThat(u4).hasSize(1);
        assertThat(u4.get(0).newlyCompleted()).isTrue();
        assertThat(membership.getAiCredits()).isEqualTo(3);
    }

    @Test
    void 일반_유저_챌린지는_GOLD_및_완주_도달해도_어뷰징_방지로_크레딧_미지급() {
        Challenge normal = buildChallenge(30L, "유저 4문제 챌린지", "SOLVE_COUNT", "전체", 4, false);
        ChallengeParticipant participant = buildParticipant(301L, 30L, 2);
        stubInMemoryChallengeFlow(normal, participant);

        List<ChallengeUpdateResponse> u3 = progressService.onProblemSubmitted(MEMBER_ID, 11L, 301L, "기하", true);
        List<ChallengeUpdateResponse> u4 = progressService.onProblemSubmitted(MEMBER_ID, 12L, 302L, "기하", true);

        assertThat(u3.get(0).newTier()).isEqualTo("GOLD");
        assertThat(u4.get(0).newlyCompleted()).isTrue();
        assertThat(membership.getAiCredits()).isEqualTo(0);
        verify(paymentMapper, never()).updateMembership(any());
    }

    private void stubInMemoryChallengeFlow(Challenge challenge, ChallengeParticipant participant) {
        Set<String> ledger = new HashSet<>();
        Set<String> tiers = new HashSet<>();

        when(progressMapper.lockActiveChallenges(eq(MEMBER_ID), eq(TODAY), anyList(), anyString()))
                .thenAnswer(inv -> "IN_PROGRESS".equals(participant.getStatus()) ? List.of(challenge) : List.of());

        when(progressMapper.lockMyParticipations(eq(MEMBER_ID), anyList()))
                .thenAnswer(inv -> "IN_PROGRESS".equals(participant.getStatus()) ? List.of(participant) : List.of());

        when(progressMapper.insertProgressIgnore(eq(participant.getParticipantId()), anyString(), eq(TODAY), any()))
                .thenAnswer(inv -> ledger.add(inv.getArgument(1)) ? 1 : 0);

        when(progressMapper.insertTierIgnore(eq(participant.getParticipantId()), anyString(), any(LocalDateTime.class)))
                .thenAnswer(inv -> tiers.add(inv.getArgument(1)) ? 1 : 0);

        when(progressMapper.updateProgress(
                eq(participant.getParticipantId()), anyInt(), any(BigDecimal.class), anyString(), any()))
                .thenAnswer(inv -> {
                    participant.setCurrentCount(inv.getArgument(1));
                    participant.setProgressRate(inv.getArgument(2));
                    participant.setStatus(inv.getArgument(3));
                    participant.setCompletedAt(inv.getArgument(4));
                    return 1;
                });
    }

    private Challenge buildChallenge(Long id, String title, String goalType, String category,
                                     int targetCount, boolean official) {
        return Challenge.builder()
                .challengeId(id)
                .creatorId(1L)
                .title(title)
                .category(category)
                .goalType(goalType)
                .targetCount(targetCount)
                .startDate(TODAY.minusDays(1))
                .endDate(TODAY.plusDays(7))
                .official(official)
                .build();
    }

    private ChallengeParticipant buildParticipant(Long participantId, Long challengeId, int currentCount) {
        return ChallengeParticipant.builder()
                .participantId(participantId)
                .challengeId(challengeId)
                .memberId(MEMBER_ID)
                .currentCount(currentCount)
                .progressRate(ChallengeParticipant.progressRate(currentCount, 4))
                .status("IN_PROGRESS")
                .joinedAt(TODAY.atStartOfDay())
                .countingSince(TODAY.atStartOfDay())
                .build();
    }
}