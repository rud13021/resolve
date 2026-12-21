package com.ssafy.resolve.domain.admin.service;

import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminMemberDetailResponse;
import com.ssafy.resolve.domain.admin.dto.AdminMemberSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminMemberStatusRequest;
import com.ssafy.resolve.domain.admin.dto.AdminMemberSummaryResponse;
import com.ssafy.resolve.domain.admin.mapper.AdminMemberMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** F1318 관리자 회원 관리: 목록 · 상세 조회, 정지 / 해제 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> STATUSES =
            Set.of(Member.STATUS_ACTIVE, Member.STATUS_INACTIVE, Member.STATUS_SUSPENDED);
    private static final Set<String> PROVIDERS = Set.of(Member.PROVIDER_LOCAL, Member.PROVIDER_GOOGLE);
    private static final Set<String> ROLES = Set.of(Member.ROLE_USER, Member.ROLE_ADMIN);

    private final AdminMemberMapper adminMemberMapper;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    /** 회원 목록 (검색 · 필터 · 페이징, 최신 가입순). 필터 값이 정해진 값이 아니면 400 */
    public PageResponse<AdminMemberSummaryResponse> getMembers(String keyword, String status, String provider,
                                                               String role, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminMemberSearchCondition condition = new AdminMemberSearchCondition(
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                filterValue(status, STATUSES),
                filterValue(provider, PROVIDERS),
                filterValue(role, ROLES),
                safeSize,
                (long) safePage * safeSize);

        List<AdminMemberSummaryResponse> members = adminMemberMapper.findAll(condition);
        long total = adminMemberMapper.countAll(condition);
        return PageResponse.of(members, safePage, safeSize, total);
    }

    /** 회원 상세. 없는 회원이면 404 */
    public AdminMemberDetailResponse getMember(Long memberId) {
        AdminMemberDetailResponse member = adminMemberMapper.findDetailById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return member;
    }

    /**
     * 회원 정지(SUSPENDED) / 해제(ACTIVE).
     * - 탈퇴(INACTIVE)로는 바꿀 수 없다 (400). 정지할 때 사유는 필수 (400, field = reason).
     * - 자기 자신 · 다른 관리자는 바꿀 수 없다 (403). 탈퇴한 회원은 바꿀 수 없다 (409).
     * - 이미 같은 상태면 바꾸지 않고 그대로 돌려준다. (정지 사유도 처음 것을 유지)
     * - 정지하면 사유 · 시각 · 처리한 관리자를 기록하고, 해제하면 비운다.
     * - 바뀌었으면 활동 로그(MEMBER_SUSPEND · MEMBER_UNSUSPEND)를 같은 트랜잭션으로 남긴다.
     */
    @Transactional
    public AdminMemberDetailResponse changeStatus(Long adminId, Long memberId, AdminMemberStatusRequest request) {
        String status = request.status().trim();
        if (!Member.STATUS_ACTIVE.equals(status) && !Member.STATUS_SUSPENDED.equals(status)) {
            throw new BusinessException(ErrorCode.INVALID_MEMBER_STATUS);
        }
        boolean suspend = Member.STATUS_SUSPENDED.equals(status);
        String reason = StringUtils.hasText(request.reason()) ? request.reason().strip() : null;
        if (suspend && reason == null) {
            throw new BusinessException(ErrorCode.SUSPEND_REASON_REQUIRED);
        }

        AdminMemberDetailResponse target = getMember(memberId);
        if (memberId.equals(adminId)) {
            throw new BusinessException(ErrorCode.ADMIN_SELF_ACTION);
        }
        if (Member.ROLE_ADMIN.equals(target.role())) {
            throw new BusinessException(ErrorCode.ADMIN_TARGET_PROTECTED);
        }
        if (Member.STATUS_INACTIVE.equals(target.status())) {
            throw new BusinessException(ErrorCode.WITHDRAWN_MEMBER_STATUS_LOCKED);
        }
        if (status.equals(target.status())) {
            return target;
        }

        int updated = suspend
                ? adminMemberMapper.suspend(memberId, reason, LocalDateTime.now(clock), adminId)
                : adminMemberMapper.activate(memberId);
        // 조회한 뒤 그 회원이 탈퇴했거나 관리자가 된 경우 (쿼리 조건에 걸려 바뀌지 않음)
        if (updated == 0) {
            throw new BusinessException(ErrorCode.MEMBER_STATUS_CHANGED);
        }
        if (suspend) {
            adminAuditService.record(adminId, AdminActionType.MEMBER_SUSPEND, memberId,
                    AdminAuditService.detail("reason", reason));
        } else {
            adminAuditService.record(adminId, AdminActionType.MEMBER_UNSUSPEND, memberId,
                    AdminAuditService.detail("previousReason", target.suspendedReason(), "reason", reason));
        }
        return getMember(memberId);
    }

    /** 비었으면 null(거르지 않음), 정해진 값이 아니면 400 */
    private static String filterValue(String value, Set<String> allowed) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (!allowed.contains(trimmed)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        return trimmed;
    }
}
