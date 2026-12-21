package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminMemberStatusRequest;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.dto.AdminReportAction;
import com.ssafy.resolve.domain.admin.dto.AdminReportDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleRequest;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportRow;
import com.ssafy.resolve.domain.admin.dto.AdminReportSummaryResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportTarget;
import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.admin.mapper.AdminReportMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.report.dto.ReportStatus;
import com.ssafy.resolve.domain.report.dto.ReportTargetType;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** F1324 관리자 신고 처리: 대상별로 묶은 신고 큐, 대상 상세, 일괄 처리 (숨김 · 작성자 정지 · 반려) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminReportService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminReportMapper adminReportMapper;
    private final AdminBoardMapper adminBoardMapper;
    private final AdminMemberService adminMemberService;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** 신고 큐. status 기본 PENDING, targetType 생략 시 글 · 댓글 모두 */
    public PageResponse<AdminReportSummaryResponse> getReports(ReportStatus status, ReportTargetType targetType,
                                                               int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String statusValue = (status == null ? ReportStatus.PENDING : status).name();
        String typeValue = targetType == null ? null : targetType.name();

        List<AdminReportSummaryResponse> rows = adminReportMapper
                .findGroups(statusValue, typeValue, safeSize, (long) safePage * safeSize)
                .stream()
                .map(AdminReportRow::toResponse)
                .toList();
        long total = adminReportMapper.countGroups(statusValue, typeValue);
        return PageResponse.of(rows, safePage, safeSize, total);
    }

    /** 신고 대상 상세. 들어온 신고가 하나도 없으면 404 */
    public AdminReportDetailResponse getReport(ReportTargetType targetType, Long targetId) {
        var reports = adminReportMapper.findReports(targetType.name(), targetId);
        if (reports.isEmpty()) {
            throw new BusinessException(ErrorCode.REPORT_NOT_FOUND);
        }
        AdminReportTarget target = adminReportMapper.findTarget(targetType.name(), targetId);
        long pending = adminReportMapper.countPending(targetType.name(), targetId);
        if (target == null) {
            return new AdminReportDetailResponse(targetType.name(), targetId, null, null, null, null,
                    false, false, true, pending, reports);
        }
        return new AdminReportDetailResponse(targetType.name(), targetId, target.boardId(), target.boardTitle(),
                target.content(), target.writer(), target.hidden(), target.boardHidden(), false, pending, reports);
    }

    /**
     * 같은 대상의 대기 중 신고를 한꺼번에 처리한다.
     * - 대기 중 신고가 없으면 409 (REPORT_NOT_PENDING)
     * - RESOLVE + suspendWriter 인데 사유가 없으면 400 (field = suspendReason)
     * - 숨김 · 정지 · 복구가 필요한데 대상이 삭제됐으면 409 (REPORT_TARGET_GONE)
     * - 작성자 정지는 회원 관리(F1318)와 같은 규칙이다 (관리자 · 탈퇴 회원은 정지할 수 없음). 이미 정지된 회원이면 그대로 둔다.
     * 하나라도 실패하면 숨김 · 정지 · 신고 상태 변경 · 활동 로그 모두 되돌린다.
     * 활동 로그는 REPORT_RESOLVE / REPORT_REJECT 한 줄 (정지했으면 MEMBER_SUSPEND 도 따로 남는다).
     */
    @Transactional
    public AdminReportHandleResponse handle(Long adminId, ReportTargetType targetType, Long targetId,
                                            AdminReportHandleRequest request) {
        boolean resolve = request.action() == AdminReportAction.RESOLVE;
        boolean hide = resolve && request.hideTarget();
        boolean suspend = resolve && request.suspendWriter();
        boolean restore = !resolve && request.restoreTarget();
        String reason = StringUtils.hasText(request.suspendReason()) ? request.suspendReason().strip() : null;
        if (suspend && reason == null) {
            throw new BusinessException(ErrorCode.SUSPEND_REASON_REQUIRED, ErrorCode.SUSPEND_REASON_REQUIRED.getMessage(),
                    "suspendReason");
        }

        String type = targetType.name();
        if (adminReportMapper.countPending(type, targetId) == 0) {
            throw new BusinessException(ErrorCode.REPORT_NOT_PENDING);
        }
        AdminReportTarget target = adminReportMapper.findTarget(type, targetId);
        if (target == null && (hide || suspend || restore)) {
            throw new BusinessException(ErrorCode.REPORT_TARGET_GONE);
        }

        boolean hidden = target != null && target.hidden();
        if ((hide && !hidden) || (restore && hidden)) {
            setHidden(targetType, targetId, hide);
            hidden = hide;
        }

        boolean suspended = false;
        if (suspend) {
            String before = adminMemberService.getMember(target.writer().memberId()).status();
            String after = adminMemberService.changeStatus(adminId, target.writer().memberId(),
                    new AdminMemberStatusRequest(Member.STATUS_SUSPENDED, reason)).status();
            suspended = !Member.STATUS_SUSPENDED.equals(before) && Member.STATUS_SUSPENDED.equals(after);
        }

        String status = (resolve ? ReportStatus.RESOLVED : ReportStatus.REJECTED).name();
        int handled = adminReportMapper.handlePending(type, targetId, status, adminId, LocalDateTime.now(clock));
        boolean hiddenChanged = target != null && hidden != target.hidden();
        adminAuditService.record(adminId, resolve ? AdminActionType.REPORT_RESOLVE : AdminActionType.REPORT_REJECT,
                AdminTargetType.valueOf(type), targetId, AdminAuditService.detail(
                        "writerId", target == null ? null : target.writer().memberId(),
                        "boardId", target == null || targetType == ReportTargetType.BOARD ? null : target.boardId(),
                        "title", target == null ? null : AdminAuditService.shorten(target.boardTitle()),
                        "handledCount", handled,
                        "hidden", hiddenChanged && hidden ? true : null,
                        "restored", hiddenChanged && !hidden ? true : null,
                        "suspended", suspended ? true : null,
                        "suspendReason", suspended ? reason : null,
                        "targetDeleted", target == null ? true : null));
        return new AdminReportHandleResponse(type, targetId, status, handled, hidden, suspended);
    }

    private void setHidden(ReportTargetType targetType, Long targetId, boolean hidden) {
        if (targetType == ReportTargetType.BOARD) {
            adminBoardMapper.updateBoardHidden(targetId, hidden);
        } else {
            adminBoardMapper.updateCommentHidden(targetId, hidden);
        }
    }
}
