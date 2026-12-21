package com.ssafy.resolve.domain.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyMap;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminMemberDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMemberStatusRequest;
import com.ssafy.resolve.domain.admin.mapper.AdminMemberMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** 관리자 회원 정지 / 해제 규칙 (F1318). AdminMemberMapper 는 모킹하고 시각은 고정한다. */
class AdminMemberServiceTest {

    private static final Long ADMIN_ID = 100L;
    private static final Long MEMBER_ID = 1L;
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0);

    private AdminMemberMapper mapper;
    private AdminMemberService service;
    private AdminAuditService audit;

    @BeforeEach
    void setUp() {
        mapper = mock(AdminMemberMapper.class);
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
        audit = mock(AdminAuditService.class);
        service = new AdminMemberService(mapper, audit, clock);
    }

    private static AdminMemberDetailResponse member(Long id, String role, String status) {
        boolean suspended = Member.STATUS_SUSPENDED.equals(status);
        return new AdminMemberDetailResponse(id, "user@resolve.com", "user01", "닉네임", "이름",
                Member.PROVIDER_LOCAL, role, status, NOW, "고등학교", null, null, 5, NOW, 0, 0, 0,
                suspended ? "사유" : null, suspended ? NOW : null, suspended ? ADMIN_ID : null);
    }

    private void given(AdminMemberDetailResponse target) {
        when(mapper.findDetailById(target.memberId())).thenReturn(target);
    }

    private void assertFails(Runnable action, ErrorCode expected, HttpStatus status) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
        assertThat(expected.getStatus()).isEqualTo(status);
        verify(mapper, never()).suspend(anyLong(), any(), any(), any());
        verify(mapper, never()).activate(anyLong());
    }

    private static AdminMemberStatusRequest suspend(String reason) {
        return new AdminMemberStatusRequest("SUSPENDED", reason);
    }

    @Test
    void 자기_자신은_정지할_수_없다() {
        given(member(ADMIN_ID, Member.ROLE_ADMIN, Member.STATUS_ACTIVE));

        assertFails(() -> service.changeStatus(ADMIN_ID, ADMIN_ID, suspend("사유")),
                ErrorCode.ADMIN_SELF_ACTION, HttpStatus.FORBIDDEN);
    }

    @Test
    void 다른_관리자는_정지할_수_없다() {
        given(member(200L, Member.ROLE_ADMIN, Member.STATUS_ACTIVE));

        assertFails(() -> service.changeStatus(ADMIN_ID, 200L, suspend("사유")),
                ErrorCode.ADMIN_TARGET_PROTECTED, HttpStatus.FORBIDDEN);
    }

    @Test
    void 사유_없이_정지하면_400_이고_reason_필드를_알려_준다() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_ACTIVE));

        assertFails(() -> service.changeStatus(ADMIN_ID, MEMBER_ID, suspend(null)),
                ErrorCode.SUSPEND_REASON_REQUIRED, HttpStatus.BAD_REQUEST);
        assertFails(() -> service.changeStatus(ADMIN_ID, MEMBER_ID, suspend("   ")),
                ErrorCode.SUSPEND_REASON_REQUIRED, HttpStatus.BAD_REQUEST);
        assertThat(ErrorCode.SUSPEND_REASON_REQUIRED.getField()).isEqualTo("reason");
    }

    @Test
    void 탈퇴_상태로는_바꿀_수_없다() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_ACTIVE));

        assertFails(() -> service.changeStatus(ADMIN_ID, MEMBER_ID, new AdminMemberStatusRequest("INACTIVE", null)),
                ErrorCode.INVALID_MEMBER_STATUS, HttpStatus.BAD_REQUEST);
    }

    @Test
    void 탈퇴한_회원은_정지할_수_없다() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_INACTIVE));

        assertFails(() -> service.changeStatus(ADMIN_ID, MEMBER_ID, suspend("사유")),
                ErrorCode.WITHDRAWN_MEMBER_STATUS_LOCKED, HttpStatus.CONFLICT);
    }

    @Test
    void 없는_회원이면_404() {
        assertFails(() -> service.changeStatus(ADMIN_ID, 999L, suspend("사유")),
                ErrorCode.MEMBER_NOT_FOUND, HttpStatus.NOT_FOUND);
    }

    @Test
    void 정지하면_사유_시각_처리한_관리자를_기록한다() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_ACTIVE));
        when(mapper.suspend(MEMBER_ID, "욕설 게시글 반복", NOW, ADMIN_ID)).thenReturn(1);

        service.changeStatus(ADMIN_ID, MEMBER_ID, suspend("  욕설 게시글 반복  "));

        verify(mapper).suspend(MEMBER_ID, "욕설 게시글 반복", NOW, ADMIN_ID);
        verify(audit).record(ADMIN_ID, AdminActionType.MEMBER_SUSPEND, MEMBER_ID,
                AdminAuditService.detail("reason", "욕설 게시글 반복"));
    }

    @Test
    void 정지를_해제하면_정지_정보를_비운다() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_SUSPENDED));
        when(mapper.activate(MEMBER_ID)).thenReturn(1);

        service.changeStatus(ADMIN_ID, MEMBER_ID, new AdminMemberStatusRequest("ACTIVE", "무시되는 사유"));

        verify(mapper).activate(MEMBER_ID);
        verify(mapper, never()).suspend(anyLong(), any(), any(), any());
        // 해제 사유는 회원 정보에는 남기지 않고 활동 로그에만 남긴다
        verify(audit).record(ADMIN_ID, AdminActionType.MEMBER_UNSUSPEND, MEMBER_ID,
                AdminAuditService.detail("previousReason", "사유", "reason", "무시되는 사유"));
    }

    @Test
    void 이미_같은_상태면_바꾸지_않고_그대로_돌려준다() {
        AdminMemberDetailResponse suspended = member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_SUSPENDED);
        given(suspended);

        assertThat(service.changeStatus(ADMIN_ID, MEMBER_ID, suspend("새 사유"))).isEqualTo(suspended);
        verify(mapper, never()).suspend(anyLong(), any(), any(), any());
        verify(audit, never()).record(any(), any(AdminActionType.class), any(), anyMap());
    }

    @Test
    void 조회한_뒤_쿼리_조건에_걸려_바뀌지_않으면_409() {
        given(member(MEMBER_ID, Member.ROLE_USER, Member.STATUS_ACTIVE));
        when(mapper.suspend(MEMBER_ID, "사유", NOW, ADMIN_ID)).thenReturn(0);

        assertThatThrownBy(() -> service.changeStatus(ADMIN_ID, MEMBER_ID, suspend("사유")))
                .extracting("errorCode").isEqualTo(ErrorCode.MEMBER_STATUS_CHANGED);
    }

    @Test
    void 목록_필터에_정해지지_않은_값을_보내면_400() {
        assertThatThrownBy(() -> service.getMembers(null, "DELETED", null, null, 0, 20))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
