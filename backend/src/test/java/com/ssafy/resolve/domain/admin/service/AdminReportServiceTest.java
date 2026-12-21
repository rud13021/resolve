package com.ssafy.resolve.domain.admin.service;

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

import com.ssafy.resolve.domain.admin.dto.AdminMemberDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminMemberStatusRequest;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.dto.AdminReportAction;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleRequest;
import com.ssafy.resolve.domain.admin.dto.AdminReportHandleResponse;
import com.ssafy.resolve.domain.admin.dto.AdminReportItem;
import com.ssafy.resolve.domain.admin.dto.AdminReportTarget;
import com.ssafy.resolve.domain.admin.mapper.AdminBoardMapper;
import com.ssafy.resolve.domain.admin.mapper.AdminReportMapper;
import com.ssafy.resolve.domain.board.dto.WriterResponse;
import com.ssafy.resolve.domain.report.dto.ReportTargetType;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 관리자 신고 처리 (F1324). 매퍼와 회원 관리 서비스는 모킹한다. */
class AdminReportServiceTest {

    private static final Long ADMIN_ID = 100L;
    private static final Long WRITER_ID = 2L;

    private AdminReportMapper reportMapper;
    private AdminBoardMapper boardMapper;
    private AdminMemberService memberService;
    private AdminReportService service;
    private AdminAuditService audit;

    @BeforeEach
    void setUp() {
        reportMapper = mock(AdminReportMapper.class);
        boardMapper = mock(AdminBoardMapper.class);
        memberService = mock(AdminMemberService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        audit = mock(AdminAuditService.class);
        service = new AdminReportService(reportMapper, boardMapper, memberService, audit, clock);
        when(reportMapper.countPending(anyString(), anyLong())).thenReturn(3L);
        when(reportMapper.handlePending(anyString(), anyLong(), anyString(), anyLong(), any())).thenReturn(3);
    }

    private static AdminReportTarget target(boolean hidden) {
        return new AdminReportTarget(10L, "제목", "본문", new WriterResponse(WRITER_ID, "작성자", false), hidden, hidden);
    }

    private static AdminMemberDetailResponse member(String status) {
        return new AdminMemberDetailResponse(WRITER_ID, null, null, "작성자", null, "LOCAL", "ROLE_USER", status,
                null, null, null, null, null, null, 0, 0, 0, null, null, null);
    }

    private static AdminReportHandleRequest resolve(boolean hide, boolean suspend, String reason) {
        return new AdminReportHandleRequest(AdminReportAction.RESOLVE, hide, suspend, reason, false);
    }

    private static void assertError(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 승인하면서_숨김과_정지를_함께_하면_대기_중_신고를_모두_RESOLVED_로_바꾼다() {
        when(reportMapper.findTarget("BOARD", 10L)).thenReturn(target(false));
        when(memberService.getMember(WRITER_ID)).thenReturn(member("ACTIVE"));
        when(memberService.changeStatus(eq(ADMIN_ID), eq(WRITER_ID), any())).thenReturn(member("SUSPENDED"));

        AdminReportHandleResponse result =
                service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(true, true, "  반복 광고  "));

        verify(boardMapper).updateBoardHidden(10L, true);
        verify(memberService).changeStatus(ADMIN_ID, WRITER_ID, new AdminMemberStatusRequest("SUSPENDED", "반복 광고"));
        verify(reportMapper).handlePending(eq("BOARD"), eq(10L), eq("RESOLVED"), eq(ADMIN_ID), any());
        assertThat(result.status()).isEqualTo("RESOLVED");
        assertThat(result.handledCount()).isEqualTo(3);
        assertThat(result.targetHidden()).isTrue();
        assertThat(result.writerSuspended()).isTrue();
        verify(audit).record(ADMIN_ID, AdminActionType.REPORT_RESOLVE, AdminTargetType.BOARD, 10L,
                AdminAuditService.detail("writerId", WRITER_ID, "boardId", null, "title", "제목", "handledCount", 3,
                        "hidden", true, "restored", null, "suspended", true, "suspendReason", "반복 광고",
                        "targetDeleted", null));
    }

    @Test
    void 정지하려면_사유가_필요하다() {
        assertThatThrownBy(() -> service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(false, true, " ")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode", "field")
                .containsExactly(ErrorCode.SUSPEND_REASON_REQUIRED, "suspendReason");
        verify(reportMapper, never()).handlePending(anyString(), anyLong(), anyString(), anyLong(), any());
    }

    @Test
    void 반려하면서_복구하면_숨겨진_댓글을_되돌린다_숨김_옵션은_무시한다() {
        when(reportMapper.findTarget("COMMENT", 5L)).thenReturn(target(true));

        AdminReportHandleResponse result = service.handle(ADMIN_ID, ReportTargetType.COMMENT, 5L,
                new AdminReportHandleRequest(AdminReportAction.REJECT, true, true, null, true));

        verify(boardMapper).updateCommentHidden(5L, false);
        verify(memberService, never()).changeStatus(anyLong(), anyLong(), any());
        verify(reportMapper).handlePending(eq("COMMENT"), eq(5L), eq("REJECTED"), eq(ADMIN_ID), any());
        assertThat(result.targetHidden()).isFalse();
    }

    @Test
    void 이미_숨겨진_대상은_다시_숨기지_않는다() {
        when(reportMapper.findTarget("BOARD", 10L)).thenReturn(target(true));

        AdminReportHandleResponse result = service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(true, false, null));

        verify(boardMapper, never()).updateBoardHidden(anyLong(), anyBoolean());
        assertThat(result.targetHidden()).isTrue();
    }

    @Test
    void 대기_중_신고가_없으면_409() {
        when(reportMapper.countPending("BOARD", 10L)).thenReturn(0L);

        assertError(() -> service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(false, false, null)),
                ErrorCode.REPORT_NOT_PENDING);
    }

    @Test
    void 삭제된_대상은_숨김_정지_없이만_처리할_수_있다() {
        assertError(() -> service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(true, false, null)),
                ErrorCode.REPORT_TARGET_GONE);

        AdminReportHandleResponse result =
                service.handle(ADMIN_ID, ReportTargetType.BOARD, 10L, resolve(false, false, null));
        assertThat(result.status()).isEqualTo("RESOLVED");
        assertThat(result.targetHidden()).isFalse();
    }

    @Test
    void 신고가_없는_대상의_상세는_404_삭제된_대상은_targetDeleted() {
        assertError(() -> service.getReport(ReportTargetType.BOARD, 10L), ErrorCode.REPORT_NOT_FOUND);

        when(reportMapper.findReports("BOARD", 11L)).thenReturn(List.of(new AdminReportItem(
                1L, new WriterResponse(3L, "신고자", false), "SPAM", null, "PENDING", null, null, null)));
        assertThat(service.getReport(ReportTargetType.BOARD, 11L).targetDeleted()).isTrue();
    }
}
