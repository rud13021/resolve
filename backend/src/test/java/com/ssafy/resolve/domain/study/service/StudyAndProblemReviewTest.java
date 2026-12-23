package com.ssafy.resolve.domain.study.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.resolve.domain.challenge.service.ChallengeProgressService;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.problem.service.ProblemService;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitRequest;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitResponse;
import com.ssafy.resolve.domain.study.dto.StudyLog;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.StudyLogRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyResponse;
import com.ssafy.resolve.domain.study.mapper.StudyLogMapper;
import com.ssafy.resolve.domain.study.mapper.WrongNoteMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudyAndProblemReviewTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-23T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    @Mock
    private ProblemMapper problemMapper;
    @Mock
    private MemberMapper memberMapper;
    @Mock
    private StudyLogMapper studyLogMapper;
    @Mock
    private WrongNoteMapper wrongNoteMapper;
    @Mock
    private ChallengeProgressService challengeProgressService;

    private ProblemService problemService;
    private StudyLogService studyLogService;

    @BeforeEach
    void setUp() {
        problemService = new ProblemService(problemMapper, memberMapper);
        studyLogService = new StudyLogService(studyLogMapper, problemMapper, challengeProgressService, FIXED_CLOCK);
    }

    @Test
    @DisplayName("문제 상세 조회: 비로그인 요청은 includeAnswer=true여도 정답·해설을 숨긴다")
    void getProblem_unauthenticated_hidesAnswer() {
        ProblemDetailResponse full = mock(ProblemDetailResponse.class);
        ProblemDetailResponse hidden = mock(ProblemDetailResponse.class);
        when(problemMapper.findById(10L)).thenReturn(full);
        when(full.withoutAnswer()).thenReturn(hidden);

        ProblemDetailResponse result = problemService.getProblem(10L, true, null);

        assertThat(result).isSameAs(hidden);
        verify(problemMapper, never()).existsSubmission(any(), any());
    }

    @Test
    @DisplayName("문제 상세 조회: 로그인 회원이 미제출 상태면 includeAnswer=true여도 정답·해설을 숨긴다")
    void getProblem_notSubmitted_hidesAnswer() {
        ProblemDetailResponse full = mock(ProblemDetailResponse.class);
        ProblemDetailResponse hidden = mock(ProblemDetailResponse.class);
        when(problemMapper.findById(10L)).thenReturn(full);
        when(problemMapper.existsSubmission(1L, 10L)).thenReturn(false);
        when(full.withoutAnswer()).thenReturn(hidden);

        ProblemDetailResponse result = problemService.getProblem(10L, true, 1L);

        assertThat(result).isSameAs(hidden);
    }

    @Test
    @DisplayName("문제 상세 조회: 제출 기록이 있는 로그인 회원에게만 정답·해설을 반환한다")
    void getProblem_submittedMember_includesAnswer() {
        ProblemDetailResponse full = mock(ProblemDetailResponse.class);
        when(problemMapper.findById(10L)).thenReturn(full);
        when(problemMapper.existsSubmission(1L, 10L)).thenReturn(true);

        ProblemDetailResponse result = problemService.getProblem(10L, true, 1L);

        assertThat(result).isSameAs(full);
        verify(full, never()).withoutAnswer();
    }

    @Test
    @DisplayName("문제 제출: 오늘 일반 학습 일지에 연결되고 오답 시 오답노트 자동 등록 및 챌린지 훅이 실행된다")
    void submitProblem_wrongAnswer_connectsDailyLogAndRegistersWrongNote() {
        ProblemDetailResponse problem = mock(ProblemDetailResponse.class);
        when(problemMapper.findById(10L)).thenReturn(problem);
        when(problem.problemId()).thenReturn(10L);
        when(problem.answer()).thenReturn("②");
        when(problem.category()).thenReturn("함수");
        when(problem.solution()).thenReturn("모범 해설");
        when(problem.conceptId()).thenReturn(100);
        when(problem.conceptName()).thenReturn("일차함수");

        StudyLog todayLog = mock(StudyLog.class);
        when(todayLog.getLogId()).thenReturn(55L);
        when(studyLogMapper.findLatestByMemberAndDate(1L, TODAY)).thenReturn(todayLog);
        when(challengeProgressService.onProblemSubmitted(eq(1L), any(), eq(10L), eq("함수"), eq(false)))
                .thenReturn(List.of());

        ProblemSubmitRequest req = mock(ProblemSubmitRequest.class);
        when(req.problemId()).thenReturn(10L);
        when(req.logId()).thenReturn(null);
        when(req.submittedAnswer()).thenReturn("①");
        when(req.addToWrongNote()).thenReturn(true);
        when(req.solvedSeconds()).thenReturn(40);

        ProblemSubmitResponse res = studyLogService.submitProblem(1L, req);

        ArgumentCaptor<StudyLogDetail> captor = ArgumentCaptor.forClass(StudyLogDetail.class);
        verify(studyLogMapper).insertDetail(captor.capture());
        StudyLogDetail saved = captor.getValue();

        assertThat(saved.getLogId()).isEqualTo(55L);
        assertThat(saved.getMemberId()).isEqualTo(1L);
        assertThat(saved.getProblemId()).isEqualTo(10L);
        assertThat(saved.isCorrect()).isFalse();
        assertThat(saved.isWrongNote()).isTrue();
        assertThat(res.correct()).isFalse();
        assertThat(res.wrongNote()).isTrue();
    }

    @Test
    @DisplayName("학습 일지 수정: 풀이가 들어 있는 일지의 날짜를 변경하면 409 STUDY_DATE_LOCKED 예외를 던진다")
    void updateLog_withDetails_changingDateThrowsConflict() {
        StudyLog existing = mock(StudyLog.class);
        when(existing.getMemberId()).thenReturn(1L);
        when(existing.getStudyDate()).thenReturn(TODAY);
        when(studyLogMapper.findById(55L)).thenReturn(existing);
        when(studyLogMapper.countDetails(55L)).thenReturn(3);

        StudyLogRequest req = mock(StudyLogRequest.class);
        when(req.studyDate()).thenReturn(TODAY.minusDays(1));

        assertThatThrownBy(() -> studyLogService.updateLog(1L, 55L, req))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.STUDY_DATE_LOCKED);

        verify(studyLogMapper, never()).updateLog(any());
    }

    @Test
    @DisplayName("학습 일지 수정: 같은 날짜로 메모를 빈 문자열로 보내면 메모가 비워진다")
    void updateLog_sameDate_clearsMemoWithEmptyString() {
        StudyLog existing = StudyLog.builder()
                .memberId(1L)
                .studyDate(TODAY)
                .title("기존 제목")
                .memo("예전 메모")
                .build();
        when(studyLogMapper.findById(55L)).thenReturn(existing);

        StudyLogRequest req = mock(StudyLogRequest.class);
        when(req.studyDate()).thenReturn(TODAY);
        when(req.title()).thenReturn(null);
        when(req.memo()).thenReturn("");

        studyLogService.updateLog(1L, 55L, req);

        assertThat(existing.getTitle()).isEqualTo("기존 제목");
        assertThat(existing.getMemo()).isEmpty();
        verify(studyLogMapper).updateLog(existing);
    }

    @Test
    @DisplayName("쌍둥이 극복 인증: 원래 틀린 문제 번호 자체로 인증하면 TWIN_PROBLEM_MISMATCH 예외를 던진다")
    void verifyWithTwin_sameProblemId_throwsMismatch() {
        StudyLogService mockedStudyLogService = mock(StudyLogService.class);
        WrongNoteService wrongNoteService = new WrongNoteService(
                wrongNoteMapper, problemMapper, problemService, mockedStudyLogService, challengeProgressService);

        StudyLogDetail wrongDetail = mock(StudyLogDetail.class);
        when(wrongDetail.isWrongNote()).thenReturn(true);
        when(wrongDetail.getMemberId()).thenReturn(1L);
        when(wrongDetail.getProblemId()).thenReturn(10L);
        when(wrongNoteMapper.findDetailById(100L)).thenReturn(wrongDetail);

        ProblemDetailResponse original = mock(ProblemDetailResponse.class);
        when(original.problemId()).thenReturn(10L);
        when(problemMapper.findById(10L)).thenReturn(original);

        WrongNoteVerifyRequest req = mock(WrongNoteVerifyRequest.class);
        when(req.twinProblemId()).thenReturn(10L);

        assertThatThrownBy(() -> wrongNoteService.verifyWithTwin(1L, 100L, req))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TWIN_PROBLEM_MISMATCH);
    }

    @Test
    @DisplayName("쌍둥이 극복 인증: 쌍둥이 문제를 틀리면 정답과 해설을 숨긴 채 미극복 상태를 유지한다")
    void verifyWithTwin_wrongAnswer_hidesCorrectAnswerAndSolution() {
        StudyLogService mockedStudyLogService = mock(StudyLogService.class);
        WrongNoteService wrongNoteService = new WrongNoteService(
                wrongNoteMapper, problemMapper, problemService, mockedStudyLogService, challengeProgressService);

        StudyLogDetail wrongDetail = mock(StudyLogDetail.class);
        when(wrongDetail.isWrongNote()).thenReturn(true);
        when(wrongDetail.getMemberId()).thenReturn(1L);
        when(wrongDetail.getDetailId()).thenReturn(100L);
        when(wrongDetail.getProblemId()).thenReturn(10L);
        when(wrongDetail.isResolved()).thenReturn(false);
        when(wrongNoteMapper.findDetailById(100L)).thenReturn(wrongDetail);

        ProblemDetailResponse original = mock(ProblemDetailResponse.class);
        when(original.problemId()).thenReturn(10L);
        when(original.conceptId()).thenReturn(50);

        ProblemDetailResponse twin = mock(ProblemDetailResponse.class);
        when(twin.problemId()).thenReturn(11L);
        when(twin.conceptId()).thenReturn(50);

        when(problemMapper.findById(10L)).thenReturn(original);
        when(problemMapper.findById(11L)).thenReturn(twin);

        WrongNoteVerifyRequest req = mock(WrongNoteVerifyRequest.class);
        when(req.twinProblemId()).thenReturn(11L);
        when(req.submittedAnswer()).thenReturn("①");
        when(req.solvedSeconds()).thenReturn(30);

        ProblemSubmitResponse submitResult = mock(ProblemSubmitResponse.class);
        when(submitResult.detailId()).thenReturn(200L);
        when(submitResult.submittedAnswer()).thenReturn("①");
        when(submitResult.correct()).thenReturn(false);
        when(submitResult.challengeUpdates()).thenReturn(List.of());
        when(mockedStudyLogService.submitProblem(eq(1L), any(ProblemSubmitRequest.class)))
                .thenReturn(submitResult);

        WrongNoteVerifyResponse res = wrongNoteService.verifyWithTwin(1L, 100L, req);

        assertThat(res.correct()).isFalse();
        assertThat(res.resolved()).isFalse();
        assertThat(res.correctAnswer()).isNull();
        assertThat(res.solution()).isNull();
    }
}