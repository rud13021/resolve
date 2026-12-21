package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminChallengeSummaryResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminChallengeMapper;
import com.ssafy.resolve.domain.challenge.dto.Challenge;
import com.ssafy.resolve.domain.challenge.dto.ChallengeCreateRequest;
import com.ssafy.resolve.domain.challenge.mapper.ChallengeMapper;
import com.ssafy.resolve.domain.challenge.service.ChallengeService;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class AdminChallengeServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final Long ADMIN = 1L;
    private static final Long CID = 5L;

    private AdminChallengeMapper adminMapper;
    private ChallengeMapper challengeMapper;
    private ChallengeService challengeService;
    private AdminAuditService audit;
    private AdminChallengeService service;

    @BeforeEach
    void setUp() {
        adminMapper = mock(AdminChallengeMapper.class);
        challengeMapper = mock(ChallengeMapper.class);
        challengeService = mock(ChallengeService.class);
        audit = mock(AdminAuditService.class);
        service = new AdminChallengeService(adminMapper, challengeMapper, challengeService, audit,
                Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE));
    }

    private static Challenge challenge(LocalDate start, LocalDate end) {
        return Challenge.builder().challengeId(CID).creatorId(7L).title("30일 챌린지").startDate(start).endDate(end)
                .official(false).build();
    }

    private static AdminChallengeSummaryResponse summary(long inProgress, long completed, long dropped) {
        return new AdminChallengeSummaryResponse(CID, "30일 챌린지", 7L, "개설자", false, "SOLVE_COUNT", "전체", 30,
                TODAY.minusDays(3), TODAY.plusDays(3), "ongoing", inProgress, completed, dropped,
                inProgress + completed, null, null);
    }

    private static ErrorCode codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("예외가 나지 않았습니다");
    }

    @Test
    void 목록의_잘못된_상태_값은_400() {
        assertThat(codeOf(() -> service.getChallenges("closed", null, null, 0, 20))).isEqualTo(ErrorCode.INVALID_INPUT);
        verifyNoInteractions(adminMapper);
    }

    @Test
    void 강제_종료는_잠근_뒤_종료일을_어제로_당기고_로그를_남긴다() {
        when(challengeMapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.minusDays(3), TODAY.plusDays(3)));
        when(adminMapper.findSummaryById(eq(CID), any())).thenReturn(summary(4, 1, 2));

        service.closeChallenge(ADMIN, CID);

        InOrder order = inOrder(challengeMapper, adminMapper);
        order.verify(challengeMapper).lockForUpdate(CID);
        order.verify(adminMapper).updateEndDate(CID, TODAY.minusDays(1));
        verify(audit).record(ADMIN, AdminActionType.CHALLENGE_CLOSE, CID, AdminAuditService.detail(
                "title", "30일 챌린지", "official", false, "previousEndDate", TODAY.plusDays(3).toString(),
                "endDate", TODAY.minusDays(1).toString(), "inProgress", 4L));
    }

    @Test
    void 이미_끝났으면_409_오늘_시작했거나_시작_전이면_409_없으면_404() {
        when(challengeMapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.minusDays(9), TODAY.minusDays(1)));
        assertThat(codeOf(() -> service.closeChallenge(ADMIN, CID))).isEqualTo(ErrorCode.CHALLENGE_ENDED);

        when(challengeMapper.lockForUpdate(CID)).thenReturn(challenge(TODAY, TODAY.plusDays(5)));
        assertThat(codeOf(() -> service.closeChallenge(ADMIN, CID))).isEqualTo(ErrorCode.CHALLENGE_CLOSE_NOT_ALLOWED);

        when(challengeMapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.plusDays(2), TODAY.plusDays(5)));
        assertThat(codeOf(() -> service.closeChallenge(ADMIN, CID))).isEqualTo(ErrorCode.CHALLENGE_CLOSE_NOT_ALLOWED);

        when(challengeMapper.lockForUpdate(CID)).thenReturn(null);
        assertThat(codeOf(() -> service.closeChallenge(ADMIN, CID))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);

        verify(adminMapper, never()).updateEndDate(anyLong(), any());
        verifyNoInteractions(audit);
    }

    @Test
    void 강제_삭제는_기여가_있어도_지우고_참여_수를_로그에_남긴다() {
        when(challengeMapper.lockForUpdate(CID)).thenReturn(challenge(TODAY.minusDays(3), TODAY.plusDays(3)));
        when(adminMapper.findSummaryById(eq(CID), any())).thenReturn(summary(4, 1, 2));

        service.deleteChallenge(ADMIN, CID);

        verify(challengeMapper).deleteChallenge(CID);
        verify(challengeMapper, never()).countOtherContributorsForUpdate(anyLong(), anyLong());
        verify(audit).record(ADMIN, AdminActionType.CHALLENGE_DELETE, CID, AdminAuditService.detail(
                "title", "30일 챌린지", "creatorId", 7L, "official", false, "participants", 7L, "completed", 1L));
    }

    @Test
    void 없는_챌린지_삭제는_404() {
        assertThat(codeOf(() -> service.deleteChallenge(ADMIN, CID))).isEqualTo(ErrorCode.CHALLENGE_NOT_FOUND);
        verify(challengeMapper, never()).deleteChallenge(anyLong());
    }

    @Test
    void 공식_개설은_챌린지_서비스에_맡기고_로그를_남긴다() {
        ChallengeCreateRequest request = new ChallengeCreateRequest(" 공식 챌린지 ", null, null, 10, null,
                TODAY, TODAY.plusDays(6), null, null, null);
        when(challengeService.createOfficialChallenge(ADMIN, request)).thenReturn(CID);

        assertThat(service.createOfficialChallenge(ADMIN, request)).isEqualTo(CID);
        verify(audit).record(ADMIN, AdminActionType.CHALLENGE_CREATE, CID, Map.of("title", "공식 챌린지"));
    }
}
