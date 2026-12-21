package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.admin.dto.AdminActionLog;
import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogRow;
import com.ssafy.resolve.domain.admin.dto.AdminAuditSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminContentOwner;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.mapper.AdminAuditMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdminAuditServiceTest {

    private static final Long ADMIN_ID = 100L;

    private AdminAuditMapper mapper;
    private AdminAuditService service;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminAuditMapper.class);
        service = new AdminAuditService(mapper, new ObjectMapper());
    }

    private AdminActionLog inserted() {
        ArgumentCaptor<AdminActionLog> captor = ArgumentCaptor.forClass(AdminActionLog.class);
        verify(mapper).insert(captor.capture());
        return captor.getValue();
    }

    @Test
    void 대상_종류는_활동_종류에서_정하고_detail_의_null_값은_뺀다() {
        service.record(ADMIN_ID, AdminActionType.MEMBER_SUSPEND, 5L,
                AdminAuditService.detail("reason", "욕설", "note", null));

        assertThat(inserted()).isEqualTo(
                new AdminActionLog(ADMIN_ID, "MEMBER_SUSPEND", "MEMBER", 5L, "{\"reason\":\"욕설\"}"));
    }

    @Test
    void detail_이_비면_null_로_저장한다() {
        service.record(ADMIN_ID, AdminActionType.PROBLEM_ACTIVATE, 5L, AdminAuditService.detail("x", null));

        assertThat(inserted().detail()).isNull();
    }

    @Test
    void 신고_처리처럼_대상_종류가_여럿인_활동은_대상_종류를_함께_넘겨야_한다() {
        assertThatThrownBy(() -> service.record(ADMIN_ID, AdminActionType.REPORT_RESOLVE, 5L, null))
                .isInstanceOf(IllegalArgumentException.class);
        verify(mapper, never()).insert(any());
    }

    @Test
    void 글_활동은_작성자와_제목을_붙이고_제목은_50자까지만_남긴다() {
        when(mapper.findBoardOwner(3L)).thenReturn(new AdminContentOwner(9L, 3L, "가".repeat(60)));

        service.recordContent(ADMIN_ID, AdminActionType.BOARD_HIDE, AdminTargetType.BOARD, 3L, null);

        assertThat(inserted().detail()).isEqualTo("{\"writerId\":9,\"title\":\"" + "가".repeat(50) + "…\"}");
    }

    @Test
    void 댓글_활동은_글_ID_도_붙이고_본문은_남기지_않는다() {
        when(mapper.findCommentOwner(7L)).thenReturn(new AdminContentOwner(9L, 3L, "글 제목"));

        service.recordContent(ADMIN_ID, AdminActionType.COMMENT_DELETE, AdminTargetType.COMMENT, 7L, null);

        AdminActionLog log = inserted();
        assertThat(log.targetType()).isEqualTo("COMMENT");
        assertThat(log.detail()).isEqualTo("{\"writerId\":9,\"boardId\":3,\"title\":\"글 제목\"}");
    }

    @Test
    void 기간은_종료일_다음날_0시_전까지이고_시작일이_늦으면_400() {
        when(mapper.findAll(any())).thenReturn(List.of());

        service.getLogs(ADMIN_ID, AdminActionType.BOARD_HIDE, null, null,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), 1, 500);

        ArgumentCaptor<AdminAuditSearchCondition> captor = ArgumentCaptor.forClass(AdminAuditSearchCondition.class);
        verify(mapper).findAll(captor.capture());
        AdminAuditSearchCondition condition = captor.getValue();
        assertThat(condition.actionType()).isEqualTo("BOARD_HIDE");
        assertThat(condition.from()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(condition.to()).isEqualTo(LocalDateTime.of(2026, 12, 4, 0, 0));
        assertThat(condition.size()).isEqualTo(100);
        assertThat(condition.offset()).isEqualTo(100);

        assertThatThrownBy(() -> service.getLogs(null, null, null, null,
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 4), 0, 20))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getField()).isEqualTo("from"));
    }

    @Test
    void 조회할_때_detail_JSON_을_객체로_바꾼다() {
        when(mapper.findAll(any())).thenReturn(List.of(new AdminAuditLogRow(1L, ADMIN_ID, "관리자", "MEMBER_SUSPEND",
                "MEMBER", 5L, "{\"reason\":\"욕설\"}", LocalDateTime.of(2026, 12, 1, 9, 0))));

        AdminAuditLogResponse log = service.getLogs(null, null, null, null, null, null, 0, 20).content().get(0);

        assertThat(log.detail().get("reason").asText()).isEqualTo("욕설");
    }

    @Test
    void 없는_회원의_제재_이력은_404() {
        when(mapper.existsMember(9L)).thenReturn(false);

        assertThatThrownBy(() -> service.getMemberHistory(9L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND));
        verify(mapper, never()).findMemberHistory(any(), anyInt());
    }

    @Test
    void 최근_활동은_1에서_30건_사이로_맞춘다() {
        service.getRecentActivities(0);
        service.getRecentActivities(500);

        verify(mapper).findRecentActivities(1);
        verify(mapper).findRecentActivities(30);
    }
}
