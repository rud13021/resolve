package com.ssafy.resolve.domain.admin.dto;

/**
 * admin_action_log.action_type: 관리자 변경 API 마다 하나씩 남기는 활동 종류와 그 대상 종류.
 * 신고 처리로 숨긴 글 · 댓글은 REPORT_RESOLVE 한 줄(detail.hidden)로 남기고, 신고 처리로 정지한 작성자는
 * MEMBER_SUSPEND 도 따로 남는다.
 */
public enum AdminActionType {
    MEMBER_SUSPEND(AdminTargetType.MEMBER),
    MEMBER_UNSUSPEND(AdminTargetType.MEMBER),
    BOARD_HIDE(AdminTargetType.BOARD),
    BOARD_UNHIDE(AdminTargetType.BOARD),
    BOARD_DELETE(AdminTargetType.BOARD),
    COMMENT_HIDE(AdminTargetType.COMMENT),
    COMMENT_UNHIDE(AdminTargetType.COMMENT),
    COMMENT_DELETE(AdminTargetType.COMMENT),
    NOTICE_SET(AdminTargetType.BOARD),
    NOTICE_UNSET(AdminTargetType.BOARD),
    NOTICE_CREATE(AdminTargetType.BOARD),
    /** 대상은 신고된 글(BOARD) 또는 댓글(COMMENT). 기록할 때 정한다. */
    REPORT_RESOLVE(null),
    REPORT_REJECT(null),
    PROBLEM_UPDATE(AdminTargetType.PROBLEM),
    PROBLEM_ACTIVATE(AdminTargetType.PROBLEM),
    PROBLEM_DEACTIVATE(AdminTargetType.PROBLEM),
    PROBLEM_REPORT_RESOLVE(AdminTargetType.PROBLEM_REPORT),
    PROBLEM_REPORT_REJECT(AdminTargetType.PROBLEM_REPORT),
    CHALLENGE_CREATE(AdminTargetType.CHALLENGE),
    /** 강제 종료: 종료일을 어제로 당긴다 */
    CHALLENGE_CLOSE(AdminTargetType.CHALLENGE),
    CHALLENGE_DELETE(AdminTargetType.CHALLENGE),
    SITE_NOTICE_CREATE(AdminTargetType.SITE_NOTICE),
    SITE_NOTICE_UPDATE(AdminTargetType.SITE_NOTICE),
    SITE_NOTICE_DELETE(AdminTargetType.SITE_NOTICE),
    BANNED_WORD_ADD(AdminTargetType.BANNED_WORD),
    BANNED_WORD_UPDATE(AdminTargetType.BANNED_WORD),
    BANNED_WORD_DELETE(AdminTargetType.BANNED_WORD);

    private final AdminTargetType targetType;

    AdminActionType(AdminTargetType targetType) {
        this.targetType = targetType;
    }

    /** 대상 종류가 하나로 정해진 활동이면 그 종류, 신고 처리처럼 여러 종류면 null */
    public AdminTargetType targetType() {
        return targetType;
    }
}
