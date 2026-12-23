package com.ssafy.resolve.domain.study.service;

import com.ssafy.resolve.domain.challenge.dto.ChallengeUpdateResponse;
import com.ssafy.resolve.domain.challenge.service.ChallengeProgressService;
import com.ssafy.resolve.domain.problem.dto.ProblemDetailResponse;
import com.ssafy.resolve.domain.problem.dto.ProblemRecommendResponse;
import com.ssafy.resolve.domain.problem.mapper.ProblemMapper;
import com.ssafy.resolve.domain.problem.service.ProblemService;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitRequest;
import com.ssafy.resolve.domain.study.dto.ProblemSubmitResponse;
import com.ssafy.resolve.domain.study.dto.StudyLogDetail;
import com.ssafy.resolve.domain.study.dto.WrongNoteClinicResponse;
import com.ssafy.resolve.domain.study.dto.WrongNoteItemResponse;
import com.ssafy.resolve.domain.study.dto.WrongNoteUpdateRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyRequest;
import com.ssafy.resolve.domain.study.dto.WrongNoteVerifyResponse;
import com.ssafy.resolve.domain.study.mapper.WrongNoteMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WrongNoteService {

    private static final Set<String> VALID_REASONS = Set.of("개념부족", "계산실수", "문제오독", "시간부족");

    private final WrongNoteMapper wrongNoteMapper;
    private final ProblemMapper problemMapper;
    private final ProblemService problemService;
    private final StudyLogService studyLogService;
    private final ChallengeProgressService challengeProgressService;

    public PageResponse<WrongNoteItemResponse> getWrongNotes(
            Long memberId, String category, String wrongReason, Boolean resolved, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        List<WrongNoteItemResponse> content = wrongNoteMapper.findWrongNotes(
                memberId, category, wrongReason, resolved, safeSize, safePage * safeSize);
        long total = wrongNoteMapper.countWrongNotes(memberId, category, wrongReason, resolved);
        return PageResponse.of(content, safePage, safeSize, total);
    }

    public WrongNoteClinicResponse getWrongNoteClinic(Long memberId, Long detailId) {
        WrongNoteItemResponse item = wrongNoteMapper.findWrongNoteById(memberId, detailId);
        if (item == null) {
            throw new BusinessException(ErrorCode.WRONG_NOTE_NOT_FOUND);
        }
        ProblemDetailResponse problem = problemMapper.findById(item.problemId());
        ProblemRecommendResponse recommend = problemService.getRecommendations(item.problemId(), memberId);
        return new WrongNoteClinicResponse(
                item,
                problem.choices(),
                problem.solution(),
                item.coachingCount() > 0,
                recommend.prerequisiteTree(),
                recommend.steppingStoneProblems(),
                recommend.twinProblems()
        );
    }

    @Transactional
    public void updateWrongNote(Long memberId, Long detailId, WrongNoteUpdateRequest request) {
        StudyLogDetail detail = getOwnedWrongNote(memberId, detailId);
        if (request.wrongReason() == null && request.wrongMemo() == null && request.resolved() == null) {
            return;
        }
        if (request.wrongReason() != null && !request.wrongReason().isBlank()
                && !VALID_REASONS.contains(request.wrongReason())) {
            throw new BusinessException(ErrorCode.INVALID_WRONG_REASON);
        }
        wrongNoteMapper.updateWrongNote(
                detail.getDetailId(),
                request.wrongReason(),
                request.wrongMemo(),
                request.resolved()
        );
    }

    /**
     * Re:Solve 3단계 극복 폐루프 — 동일 개념의 쌍둥이 문제를 직접 맞혀야 극복 완료(is_resolved=1)로 전환
     */
    @Transactional
    public WrongNoteVerifyResponse verifyWithTwin(Long memberId, Long detailId, WrongNoteVerifyRequest request) {
        StudyLogDetail wrongDetail = getOwnedWrongNote(memberId, detailId);
        ProblemDetailResponse originalProblem = problemMapper.findById(wrongDetail.getProblemId());
        ProblemDetailResponse twinProblem = problemMapper.findById(request.twinProblemId());
        if (twinProblem == null) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        boolean sameProblem = twinProblem.problemId().equals(originalProblem.problemId());
        if (sameProblem || !originalProblem.conceptId().equals(twinProblem.conceptId())) {
            throw new BusinessException(ErrorCode.TWIN_PROBLEM_MISMATCH);
        }

        ProblemSubmitResponse submitResult = studyLogService.submitProblem(memberId, new ProblemSubmitRequest(
                twinProblem.problemId(), null, request.submittedAnswer(), request.solvedSeconds(), null
        ));

        boolean resolved = wrongDetail.isResolved();
        String message;
        // 챌린지 반영: 쌍둥이 문제 제출분 + 극복분을 챌린지별로 합친다 (같은 챌린지는 마지막 값만)
        Map<Long, ChallengeUpdateResponse> challengeUpdates = new LinkedHashMap<>();
        submitResult.challengeUpdates().forEach(update -> challengeUpdates.put(update.challengeId(), update));
        if (submitResult.correct()) {
            // 이번에 처음 극복했을 때(is_resolved 0 → 1)만 오답 격파 챌린지에 반영한다. (이미 극복한 오답 재인증은 반영 안 함)
            boolean newlyResolved = wrongNoteMapper.markResolved(wrongDetail.getDetailId()) == 1;
            if (newlyResolved) {
                challengeProgressService.onWrongNoteResolved(memberId, wrongDetail.getDetailId(),
                                originalProblem.category())
                        .forEach(update -> challengeUpdates.put(update.challengeId(), update));
            }
            resolved = true;
            message = "쌍둥이 문제를 정확히 해결하여 오답 극복 인증이 완료되었습니다!";
        } else {
            message = "아직 오답입니다. 선수 개념 징검다리 문제나 AI 튜터로 원인을 점검한 뒤 다시 도전해 보세요.";
        }

        boolean correct = submitResult.correct();
        return new WrongNoteVerifyResponse(
                wrongDetail.getDetailId(),
                twinProblem.problemId(),
                submitResult.detailId(),
                submitResult.submittedAnswer(),
                correct ? submitResult.correctAnswer() : null,
                correct,
                resolved,
                correct ? submitResult.solution() : null,
                message,
                List.copyOf(challengeUpdates.values())
        );
    }

    @Transactional
    public void removeWrongNote(Long memberId, Long detailId) {
        StudyLogDetail detail = getOwnedWrongNote(memberId, detailId);
        wrongNoteMapper.removeWrongNote(detail.getDetailId());
    }

    private StudyLogDetail getOwnedWrongNote(Long memberId, Long detailId) {
        StudyLogDetail detail = wrongNoteMapper.findDetailById(detailId);
        if (detail == null || !detail.isWrongNote()) {
            throw new BusinessException(ErrorCode.WRONG_NOTE_NOT_FOUND);
        }
        if (!detail.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.NOT_WRONG_NOTE_OWNER);
        }
        return detail;
    }
}