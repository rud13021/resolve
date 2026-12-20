package com.ssafy.resolve.domain.study.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.service.ChallengeProgressService;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.problem.service.ProblemService;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitRequest;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitResponse;
import com.ssafy.resolve.domain.study.dto.StudyLog;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyResponse;
import com.ssafy.resolve.domain.study.mapper.StudyLogMapper;
import com.ssafy.resolve.domain.study.mapper.WrongNoteMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.ZoneId;


/**
 * 문제 제출 · 쌍둥이 극복 → 챌린지 진행도 호출 교체 (설계 §5-2, C6). 챌린지 쪽 규칙은 ChallengeProgressServiceTest 에서 본다.
 */
class StudyChallengeHookTest {

    private static final Long ME = 1L;

    private StudyLogMapper studyLogMapper;
    private ProblemMapper problemMapper;
    private WrongNoteMapper wrongNoteMapper;
    private ChallengeProgressService progress;
    private StudyLogService studyLogService;
    private WrongNoteService wrongNoteService;

    @BeforeEach
    void setUp() {
        studyLogMapper = mock(StudyLogMapper.class);
        problemMapper = mock(ProblemMapper.class);
        wrongNoteMapper = mock(WrongNoteMapper.class);
        progress = mock(ChallengeProgressService.class);
        Clock fixedClock = Clock.fixed(
                java.time.Instant.parse("2026-12-20T00:00:00Z"),
                ZoneId.of("Asia/Seoul")
        );
        studyLogService = new StudyLogService(studyLogMapper, problemMapper, progress, fixedClock);
        wrongNoteService = new WrongNoteService(wrongNoteMapper, problemMapper, mock(ProblemService.class),
                studyLogService, progress);

        when(studyLogMapper.findLatestByMemberAndDate(any(), any()))
                .thenReturn(StudyLog.builder().logId(3L).memberId(ME).build());
        when(studyLogMapper.insertDetail(any())).thenAnswer(inv -> {
            ((StudyLogDetail) inv.getArgument(0)).setDetailId(500L);
            return 1;
        });
        problem(10L, "함수", "3", 77);
        problem(20L, "기하", "5", 77);
    }

    private void problem(Long id, String category, String answer, int conceptId) {
        when(problemMapper.findById(id)).thenReturn(new ProblemDetailResponse(id, "C" + id, "고등학교", "1학년", null,
                category, "단답형", "중", null, "문제", null, answer, "풀이", conceptId, "개념", null));
    }

    private static ChallengeUpdateResponse update(long challengeId, int count) {
        return new ChallengeUpdateResponse(challengeId, "챌린지", "SOLVE_COUNT", count, 10,
                BigDecimal.valueOf(count * 10L), false, null, null);
    }

    @Test
    void 제출하면_방금_넣은_풀이로_챌린지_진행도를_반영하고_응답에_담는다() {
        when(progress.onProblemSubmitted(ME, 500L, 10L, "함수", true)).thenReturn(List.of(update(1, 4)));
        ProblemSubmitResponse response = studyLogService.submitProblem(ME,
                new ProblemSubmitRequest(10L, null, "3", 30, null));

        assertThat(response.correct()).isTrue();
        assertThat(response.challengeUpdates()).extracting(ChallengeUpdateResponse::challengeId).containsExactly(1L);
        verify(progress).onProblemSubmitted(ME, 500L, 10L, "함수", true);
    }

    @Test
    void 반영된_챌린지가_없으면_빈_배열() {
        when(progress.onProblemSubmitted(anyLong(), anyLong(), anyLong(), anyString(), anyBoolean()))
                .thenReturn(List.of());
        ProblemSubmitResponse response = studyLogService.submitProblem(ME,
                new ProblemSubmitRequest(10L, null, "9", 30, null));
        assertThat(response.correct()).isFalse();
        assertThat(response.challengeUpdates()).isNotNull().isEmpty();
    }

    // T-P21: 같은 트랜잭션(REQUIRED) — 챌린지 반영 예외는 삼키지 않고 제출까지 실패(롤백)시킨다
    @Test
    void 챌린지_반영이_실패하면_제출도_실패한다() throws Exception {
        when(progress.onProblemSubmitted(anyLong(), anyLong(), anyLong(), anyString(), anyBoolean()))
                .thenThrow(new IllegalStateException("challenge failure"));
        assertThatThrownBy(() -> studyLogService.submitProblem(ME, new ProblemSubmitRequest(10L, null, "3", 30, null)))
                .isInstanceOf(IllegalStateException.class);

        Transactional submit = StudyLogService.class.getMethod("submitProblem", Long.class,
                ProblemSubmitRequest.class).getAnnotation(Transactional.class);
        Transactional hook = ChallengeProgressService.class.getMethod("onProblemSubmitted", Long.class, Long.class,
                Long.class, String.class, boolean.class).getAnnotation(Transactional.class);
        assertThat(submit.readOnly()).isFalse();
        assertThat(hook.propagation()).isEqualTo(Propagation.REQUIRED);
    }

    private StudyLogDetail wrongNote(boolean resolved) {
        return StudyLogDetail.builder().detailId(900L).memberId(ME).problemId(10L).wrongNote(true)
                .resolved(resolved).build();
    }

    // T-P9 · T-P11
    @Test
    void 쌍둥이_극복에_성공하면_원래_오답_영역으로_오답_격파를_반영하고_결과를_합친다() {
        when(wrongNoteMapper.findDetailById(900L)).thenReturn(wrongNote(false));
        when(wrongNoteMapper.markResolved(900L)).thenReturn(1);
        when(progress.onProblemSubmitted(ME, 500L, 20L, "기하", true)).thenReturn(List.of(update(1, 4), update(2, 1)));
        when(progress.onWrongNoteResolved(ME, 900L, "함수")).thenReturn(List.of(update(3, 2)));

        WrongNoteVerifyResponse response = wrongNoteService.verifyWithTwin(ME, 900L,
                new WrongNoteVerifyRequest(20L, "5", 40));

        assertThat(response.resolved()).isTrue();
        assertThat(response.challengeUpdates()).extracting(ChallengeUpdateResponse::challengeId)
                .containsExactly(1L, 2L, 3L);
        verify(progress).onWrongNoteResolved(ME, 900L, "함수");
    }

    // T-P10
    @Test
    void 이미_극복한_오답은_다시_인증해도_오답_격파에_반영하지_않는다() {
        when(wrongNoteMapper.findDetailById(900L)).thenReturn(wrongNote(true));
        when(wrongNoteMapper.markResolved(900L)).thenReturn(0);
        when(progress.onProblemSubmitted(anyLong(), anyLong(), anyLong(), anyString(), anyBoolean()))
                .thenReturn(List.of());

        WrongNoteVerifyResponse response = wrongNoteService.verifyWithTwin(ME, 900L,
                new WrongNoteVerifyRequest(20L, "5", 40));
        assertThat(response.resolved()).isTrue();
        verify(progress, never()).onWrongNoteResolved(anyLong(), anyLong(), anyString());
    }

    @Test
    void 쌍둥이_문제를_틀리면_극복_처리도_반영도_없다() {
        when(wrongNoteMapper.findDetailById(900L)).thenReturn(wrongNote(false));
        when(progress.onProblemSubmitted(anyLong(), anyLong(), anyLong(), anyString(), anyBoolean()))
                .thenReturn(List.of(update(1, 5)));
        WrongNoteVerifyResponse response = wrongNoteService.verifyWithTwin(ME, 900L,
                new WrongNoteVerifyRequest(20L, "1", 40));
        assertThat(response.resolved()).isFalse();
        assertThat(response.challengeUpdates()).hasSize(1);
        verify(wrongNoteMapper, never()).markResolved(anyLong());
        verify(progress, never()).onWrongNoteResolved(anyLong(), anyLong(), eq("함수"));
    }
}
