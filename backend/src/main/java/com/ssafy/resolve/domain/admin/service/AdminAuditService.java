package com.ssafy.resolve.domain.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.admin.dto.AdminActionLog;
import com.ssafy.resolve.domain.admin.dto.AdminActionType;
import com.ssafy.resolve.domain.admin.dto.AdminActivityResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogResponse;
import com.ssafy.resolve.domain.admin.dto.AdminAuditLogRow;
import com.ssafy.resolve.domain.admin.dto.AdminAuditSearchCondition;
import com.ssafy.resolve.domain.admin.dto.AdminContentOwner;
import com.ssafy.resolve.domain.admin.dto.AdminTargetType;
import com.ssafy.resolve.domain.admin.mapper.AdminAuditMapper;
import com.ssafy.resolve.global.common.PageResponse;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * F1330 관리자 활동 로그: 기록과 조회, F1331 대시보드 최근 활동.
 * 기록(record*)은 관리자 변경 서비스의 트랜잭션 안에서만 부를 수 있다. (MANDATORY: 변경이 되돌려지면 로그도 되돌려진다)
 * detail 에는 사유 · 변경 전후 요약만 담는다. (글 · 댓글 본문, 문제 본문 원문은 담지 않는다. 글 제목은 50자까지)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAuditService {

    static final int MAX_PAGE_SIZE = 100;
    static final int MEMBER_HISTORY_LIMIT = 50;
    static final int MAX_ACTIVITY_LIMIT = 30;
    static final int MAX_TITLE_LENGTH = 50;

    private final AdminAuditMapper adminAuditMapper;
    private final ObjectMapper objectMapper;

    /** 대상 종류가 하나로 정해진 활동을 기록한다. detail 의 null 값은 빼고 저장한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long adminId, AdminActionType action, Long targetId, Map<String, Object> detail) {
        if (action.targetType() == null) {
            throw new IllegalArgumentException(action + " 는 대상 종류를 함께 넘겨야 합니다.");
        }
        record(adminId, action, action.targetType(), targetId, detail);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long adminId, AdminActionType action, AdminTargetType targetType, Long targetId,
                       Map<String, Object> detail) {
        adminAuditMapper.insert(new AdminActionLog(adminId, action.name(), targetType.name(), targetId,
                toJson(detail)));
    }

    /**
     * 글 · 댓글 활동을 기록한다. detail 에 작성자 ID(writerId) · 글 ID · 글 제목을 붙인다.
     * (삭제 전에 불러야 작성자를 찾을 수 있다. 회원 제재 이력은 writerId 로 찾는다)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordContent(Long adminId, AdminActionType action, AdminTargetType targetType, Long targetId,
                              Map<String, Object> extra) {
        AdminContentOwner owner = targetType == AdminTargetType.BOARD
                ? adminAuditMapper.findBoardOwner(targetId)
                : adminAuditMapper.findCommentOwner(targetId);
        Map<String, Object> detail = new LinkedHashMap<>();
        if (owner != null) {
            detail.put("writerId", owner.writerId());
            if (targetType == AdminTargetType.COMMENT) {
                detail.put("boardId", owner.boardId());
            }
            detail.put("title", shorten(owner.title()));
        }
        if (extra != null) {
            detail.putAll(extra);
        }
        record(adminId, action, targetType, targetId, detail);
    }

    /**
     * 활동 로그 목록 (최신순). 기간은 from ~ to 날짜(둘 다 포함). from 이 to 보다 늦으면 400 (field = from)
     */
    public PageResponse<AdminAuditLogResponse> getLogs(Long adminId, AdminActionType action, AdminTargetType targetType,
                                                       Long targetId, LocalDate from, LocalDate to, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "시작일이 종료일보다 늦어요.", "from");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        AdminAuditSearchCondition condition = new AdminAuditSearchCondition(
                adminId,
                action == null ? null : action.name(),
                targetType == null ? null : targetType.name(),
                targetId,
                from == null ? null : from.atStartOfDay(),
                to == null ? null : to.plusDays(1).atStartOfDay(),
                safeSize,
                (long) safePage * safeSize);
        List<AdminAuditLogResponse> logs = adminAuditMapper.findAll(condition).stream().map(this::toResponse).toList();
        return PageResponse.of(logs, safePage, safeSize, adminAuditMapper.countAll(condition));
    }

    /** 회원 제재 이력 (최신 50건). 없는 회원이면 404 */
    public List<AdminAuditLogResponse> getMemberHistory(Long memberId) {
        if (!adminAuditMapper.existsMember(memberId)) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return adminAuditMapper.findMemberHistory(memberId, MEMBER_HISTORY_LIMIT).stream()
                .map(this::toResponse)
                .toList();
    }

    /** 최근 가입 · 관리자 활동 (limit 1~30) */
    public List<AdminActivityResponse> getRecentActivities(int limit) {
        return adminAuditMapper.findRecentActivities(Math.min(Math.max(limit, 1), MAX_ACTIVITY_LIMIT));
    }

    private AdminAuditLogResponse toResponse(AdminAuditLogRow row) {
        return new AdminAuditLogResponse(row.logId(), row.adminId(), row.adminNickname(), row.actionType(),
                row.targetType(), row.targetId(), parse(row.detail()), row.createdAt());
    }

    private String toJson(Map<String, Object> detail) {
        if (detail == null) {
            return null;
        }
        Map<String, Object> compact = new LinkedHashMap<>();
        detail.forEach((key, value) -> {
            if (value != null) {
                compact.put(key, value);
            }
        });
        if (compact.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(compact);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("활동 로그 detail 직렬화 실패", e);
        }
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    static String shorten(String title) {
        if (title == null || title.length() <= MAX_TITLE_LENGTH) {
            return title;
        }
        return title.substring(0, MAX_TITLE_LENGTH) + "…";
    }

    /** null 값을 허용하는 작은 detail 맵 (Map.of 는 null 을 받지 않는다) */
    public static Map<String, Object> detail(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
