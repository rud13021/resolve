package com.ssafy.resolve.domain.report.service;

import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.board.dto.Board;
import com.ssafy.resolve.domain.board.dto.Comment;
import com.ssafy.resolve.domain.board.mapper.BoardMapper;
import com.ssafy.resolve.domain.board.mapper.CommentMapper;
import com.ssafy.resolve.domain.member.service.MemberService;
import com.ssafy.resolve.domain.report.dto.ProblemReport;
import com.ssafy.resolve.domain.report.dto.ProblemReportRequest;
import com.ssafy.resolve.domain.report.dto.Report;
import com.ssafy.resolve.domain.report.dto.ReportProperties;
import com.ssafy.resolve.domain.report.dto.ReportRequest;
import com.ssafy.resolve.domain.report.dto.ReportTargetType;
import com.ssafy.resolve.domain.report.mapper.ReportMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 사용자 신고 (F1323 게시글 · 댓글, F1325 문제 오류).
 * 신고는 저장만 하고, 처리는 관리자 화면에서 한다. 같은 대상에 대기 중 신고가 app.report.auto-hide-threshold 건 이상 쌓이면 자동으로 숨긴다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportMapper reportMapper;
    private final BoardMapper boardMapper;
    private final CommentMapper commentMapper;
    private final AdminBoardMapper adminBoardMapper;
    private final MemberService memberService;
    private final ReportProperties reportProperties;

    /**
     * 게시글 · 댓글 신고 → 신고 ID.
     * - 일반 화면에서 볼 수 없는 대상(없는 글 · 숨긴 글 · 숨긴 글의 댓글)은 404, 이미 숨긴 댓글은 409
     * - 내 글 · 댓글은 400, 같은 대상을 다시 신고하면 409
     * - 저장 후 대기 중 신고가 기준 이상이면 대상을 숨긴다. (신고한 사람에게는 알리지 않는다)
     */
    @Transactional
    public Long report(Long memberId, ReportRequest request) {
        memberService.getActiveMember(memberId);
        ReportTargetType type = request.targetType();
        Long targetId = request.targetId();
        Long writerId = type == ReportTargetType.BOARD ? visibleBoardWriter(targetId) : visibleCommentWriter(targetId);

        if (writerId.equals(memberId)) {
            throw new BusinessException(ErrorCode.REPORT_OWN_CONTENT);
        }
        if (reportMapper.existsByReporter(memberId, type.name(), targetId)) {
            throw new BusinessException(ErrorCode.REPORT_DUPLICATE);
        }

        Report report = Report.builder()
                .reporterId(memberId)
                .targetType(type.name())
                .targetId(targetId)
                .reasonType(request.reasonType().name())
                .reasonDetail(StringUtils.hasText(request.reasonDetail()) ? request.reasonDetail().strip() : null)
                .build();
        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException e) {
            // 같은 신고가 동시에 두 번 들어온 경우 (UNIQUE 위반)
            throw new BusinessException(ErrorCode.REPORT_DUPLICATE);
        }

        autoHideIfNeeded(type, targetId);
        return report.getReportId();
    }

    /** 문제 오류 신고 → 신고 ID. 없는 문제 404, 같은 문제에 내 대기 중 신고가 있으면 409. 비활성 문제도 신고할 수 있다. */
    @Transactional
    public Long reportProblem(Long memberId, Long problemId, ProblemReportRequest request) {
        memberService.getActiveMember(memberId);
        if (!boardMapper.existsProblem(problemId)) {
            throw new BusinessException(ErrorCode.PROBLEM_NOT_FOUND);
        }
        if (reportMapper.existsPendingProblemReport(memberId, problemId)) {
            throw new BusinessException(ErrorCode.PROBLEM_REPORT_DUPLICATE);
        }
        ProblemReport report = ProblemReport.builder()
                .problemId(problemId)
                .reporterId(memberId)
                .reason(request.reason().strip())
                .build();
        reportMapper.insertProblemReport(report);
        return report.getProblemReportId();
    }

    private Long visibleBoardWriter(Long boardId) {
        Board board = boardMapper.findById(boardId);
        if (board == null || board.isHidden()) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        return board.getMemberId();
    }

    private Long visibleCommentWriter(Long commentId) {
        Comment comment = commentMapper.findById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND);
        }
        Board board = boardMapper.findById(comment.getBoardId());
        if (board == null || board.isHidden()) {
            throw new BusinessException(ErrorCode.BOARD_NOT_FOUND);
        }
        if (comment.isHidden()) {
            throw new BusinessException(ErrorCode.REPORT_TARGET_HIDDEN);
        }
        return comment.getMemberId();
    }

    private void autoHideIfNeeded(ReportTargetType type, Long targetId) {
        int threshold = reportProperties.autoHideThreshold();
        if (threshold <= 0 || reportMapper.countPending(type.name(), targetId) < threshold) {
            return;
        }
        if (type == ReportTargetType.BOARD) {
            adminBoardMapper.updateBoardHidden(targetId, true);
        } else {
            adminBoardMapper.updateCommentHidden(targetId, true);
        }
    }
}
