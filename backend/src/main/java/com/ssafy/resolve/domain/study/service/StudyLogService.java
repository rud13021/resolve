package com.ssafy.resolve.domain.study.service;

import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.service.ChallengeProgressService;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.study.dto.DiagnosticSubmitRequest;
import com.ssafy.resolve.domain.study.dto.DiagnosticSubmitResponse;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitRequest;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitResponse;
import com.ssafy.resolve.domain.study.dto.StudyDetailItemResponse;
import com.ssafy.resolve.domain.study.dto.StudyLog;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.StudyLogDetailResponse;
import com.ssafy.resolve.domain.study.dto.StudyLogRequest;
import com.ssafy.resolve.domain.study.dto.StudyLogSummaryResponse;
import com.ssafy.resolve.domain.study.mapper.StudyLogMapper;
import com.ssafy.resolve.domain.study.util.AnswerGrader;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyLogService {

    private static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

    private final StudyLogMapper studyLogMapper;
    private final ProblemMapper problemMapper;
    private final ChallengeProgressService challengeProgressService;
    private final Clock clock;

    public List<StudyLogSummaryResponse> getMyLogs(Long memberId, LocalDate fromDate, LocalDate toDate) {
        return studyLogMapper.findLogsByMember(memberId, fromDate, toDate);
    }

    public StudyLogDetailResponse getLogDetail(Long memberId, Long logId) {
        StudyLog log = getOwnedLog(memberId, logId);
        List<StudyDetailItemResponse> details = studyLogMapper.findDetailsByLogId(logId);
        int correctCount = (int) details.stream().filter(StudyDetailItemResponse::correct).count();
        return new StudyLogDetailResponse(
                log.getLogId(), log.getStudyDate(), log.getTitle(), log.getMemo(),
                details.size(), correctCount, log.getCreatedAt(), log.getUpdatedAt(), details
        );
    }

    @Transactional
    public Long createLog(Long memberId, StudyLogRequest request) {
        LocalDate date = request.studyDate() != null ? request.studyDate() : todayKst();
        String title = (request.title() == null || request.title().isBlank())
                ? date + " 수학 학습"
                : request.title().trim();
        StudyLog log = StudyLog.builder()
                .memberId(memberId)
                .studyDate(date)
                .title(title)
                .memo(request.memo())
                .build();
        studyLogMapper.insertLog(log);
        return log.getLogId();
    }

    @Transactional
    public void updateLog(Long memberId, Long logId, StudyLogRequest request) {
        StudyLog log = getOwnedLog(memberId, logId);
        if (request.studyDate() != null && !request.studyDate().equals(log.getStudyDate())) {
            // 풀이 날짜의 기준은 solved_at 이므로, 풀이가 있으면 일지 날짜도 고정한다
            if (studyLogMapper.countDetails(logId) > 0) {
                throw new BusinessException(ErrorCode.STUDY_DATE_LOCKED);
            }
            log.setStudyDate(request.studyDate());
        }
        if (request.title() != null && !request.title().isBlank()) {
            log.setTitle(request.title().trim());
        }
        if (request.memo() != null) {
            log.setMemo(request.memo());
        }
        studyLogMapper.updateLog(log);
    }

    @Transactional
    public void deleteLog(Long memberId, Long logId) {
        getOwnedLog(memberId, logId);
        studyLogMapper.deleteLog(logId);
    }

    @Transactional
    public ProblemSubmitResponse submitProblem(Long memberId, ProblemSubmitRequest request) {
        ProblemDetailResponse problem = problemMapper.findById(request.problemId());
        if (problem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }

        Long targetLogId = resolveOrCreateLogId(memberId, request.logId());
        boolean correct = AnswerGrader.isCorrect(request.submittedAnswer(), problem.answer());
        boolean wrongNote = !correct && !Boolean.FALSE.equals(request.addToWrongNote());

        StudyLogDetail detail = StudyLogDetail.builder()
                .logId(targetLogId)
                .memberId(memberId)
                .problemId(problem.problemId())
                .submittedAnswer(request.submittedAnswer().trim())
                .correct(correct)
                .wrongNote(wrongNote)
                .resolved(false)
                .solvedSeconds(request.solvedSeconds())
                .build();
        studyLogMapper.insertDetail(detail);
        // 챌린지 진행도: 같은 트랜잭션에서 반영한다. (중복 방지 · 영역 · 기간 판정은 ChallengeProgressService)
        List<ChallengeUpdateResponse> challengeUpdates = challengeProgressService.onProblemSubmitted(
                memberId, detail.getDetailId(), problem.problemId(), problem.category(), correct);

        return new ProblemSubmitResponse(
                detail.getDetailId(),
                targetLogId,
                problem.problemId(),
                detail.getSubmittedAnswer(),
                problem.answer(),
                correct,
                wrongNote,
                problem.solution(),
                problem.conceptId(),
                problem.conceptName(),
                challengeUpdates
        );
    }

    @Transactional
    public DiagnosticSubmitResponse submitDiagnostic(Long memberId, DiagnosticSubmitRequest request) {
        LocalDate today = todayKst();
        StudyLog diagnosticLog = StudyLog.builder()
                .memberId(memberId)
                .studyDate(today)
                .title(today + " 3분 개념 진단")
                .memo("영역별 5문항 빠른 진단 결과")
                .build();
        studyLogMapper.insertLog(diagnosticLog);

        List<ProblemSubmitResponse> results = new ArrayList<>();
        Map<String, int[]> categoryStats = new LinkedHashMap<>();

        for (DiagnosticSubmitRequest.AnswerItem item : request.items()) {
            ProblemDetailResponse problem = problemMapper.findById(item.problemId());
            if (problem == null) {
                throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
            }
            ProblemSubmitResponse res = submitProblem(memberId, new ProblemSubmitRequest(
                    item.problemId(), diagnosticLog.getLogId(), item.submittedAnswer(), item.solvedSeconds(), null
            ));
            results.add(res);

            int[] stat = categoryStats.computeIfAbsent(problem.category(), k -> new int[2]);
            stat[0]++;
            if (res.correct()) {
                stat[1]++;
            }
        }

        int totalCount = results.size();
        int correctCount = (int) results.stream().filter(ProblemSubmitResponse::correct).count();
        double overallAccuracy = totalCount == 0 ? 0.0 : Math.round(correctCount * 1000.0 / totalCount) / 10.0;

        List<DiagnosticSubmitResponse.CategoryResult> categoryResults = categoryStats.entrySet().stream()
                .map(entry -> {
                    int total = entry.getValue()[0];
                    int correct = entry.getValue()[1];
                    double rate = total == 0 ? 0.0 : Math.round(correct * 1000.0 / total) / 10.0;
                    return new DiagnosticSubmitResponse.CategoryResult(entry.getKey(), total, correct, rate);
                })
                .toList();

        String weakestCategory = categoryResults.stream()
                .min(Comparator.comparingDouble(DiagnosticSubmitResponse.CategoryResult::accuracyRate))
                .map(DiagnosticSubmitResponse.CategoryResult::category)
                .orElse(null);

        return new DiagnosticSubmitResponse(
                diagnosticLog.getLogId(),
                totalCount,
                correctCount,
                overallAccuracy,
                weakestCategory,
                categoryResults,
                results
        );
    }

    private StudyLog getOwnedLog(Long memberId, Long logId) {
        StudyLog log = studyLogMapper.findById(logId);
        if (log == null) {
            throw new BusinessException(ErrorCode.STUDY_LOG_NOT_FOUND);
        }
        if (!log.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_STUDY_LOG_OWNER);
        }
        return log;
    }

    private Long resolveOrCreateLogId(Long memberId, Long requestedLogId) {
        if (requestedLogId != null) {
            return getOwnedLog(memberId, requestedLogId).getLogId();
        }
        LocalDate today = todayKst();
        StudyLog existing = studyLogMapper.findLatestByMemberAndDate(memberId, today);
        if (existing != null) {
            return existing.getLogId();
        }
        StudyLog created = StudyLog.builder()
                .memberId(memberId)
                .studyDate(today)
                .title(today + " 수학 학습")
                .build();
        studyLogMapper.insertLog(created);
        return created.getLogId();
    }

    private LocalDate todayKst() {
        return LocalDate.now(clock.withZone(KOREA_ZONE));
    }
}