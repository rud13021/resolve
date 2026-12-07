package com.ssafy.resolve.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 서비스 전역 에러 코드. 도메인별 에러는 이 enum 에 추가한다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않거나 만료된 토큰입니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
    CONFLICT(HttpStatus.CONFLICT, "이미 존재하는 데이터입니다."),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "업로드 가능한 파일 크기(10MB)를 초과했습니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),

    // 회원 · 인증
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    DUPLICATE_NICKNAME(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다."),
    INACTIVE_MEMBER(HttpStatus.UNAUTHORIZED, "탈퇴했거나 존재하지 않는 회원입니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
    CURRENT_PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST, "비밀번호를 변경하려면 현재 비밀번호를 입력해야 합니다."),
    NEW_PASSWORD_REQUIRED(HttpStatus.BAD_REQUEST, "새 비밀번호를 입력해 주세요."),
    RESERVED_NICKNAME(HttpStatus.BAD_REQUEST, "사용할 수 없는 닉네임입니다."),

    // 팔로우
    CANNOT_FOLLOW_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 팔로우할 수 없습니다."),
    ALREADY_FOLLOWING(HttpStatus.CONFLICT, "이미 팔로우한 회원입니다."),
    FOLLOW_NOT_FOUND(HttpStatus.NOT_FOUND, "팔로우하지 않은 회원입니다."),
    INVALID_FOLLOW_TYPE(HttpStatus.BAD_REQUEST, "type 은 following 또는 follower 여야 합니다."),

    // 문제
    PROBLEM_NOT_FOUND(HttpStatus.NOT_FOUND, "문제를 찾을 수 없습니다."),

    // 커뮤니티
    BOARD_NOT_FOUND(HttpStatus.NOT_FOUND, "게시글을 찾을 수 없습니다."),
    NOT_BOARD_WRITER(HttpStatus.FORBIDDEN, "본인이 작성한 게시글만 수정 · 삭제할 수 있습니다."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),
    NOT_COMMENT_WRITER(HttpStatus.FORBIDDEN, "본인이 작성한 댓글만 수정 · 삭제할 수 있습니다."),

	// 문제 · 개념
    CONCEPT_NOT_FOUND(HttpStatus.NOT_FOUND, "수학 개념을 찾을 수 없습니다."),

    // 학습 기록 · 오답노트
    STUDY_LOG_NOT_FOUND(HttpStatus.NOT_FOUND, "학습 기록을 찾을 수 없습니다."),
    NOT_STUDY_LOG_OWNER(HttpStatus.FORBIDDEN, "본인의 학습 기록만 조회 · 수정 · 삭제할 수 있습니다."),
    WRONG_NOTE_NOT_FOUND(HttpStatus.NOT_FOUND, "오답노트 항목을 찾을 수 없습니다."),
    NOT_WRONG_NOTE_OWNER(HttpStatus.FORBIDDEN, "본인의 오답노트만 수정 · 삭제할 수 있습니다."),
    INVALID_WRONG_REASON(HttpStatus.BAD_REQUEST, "오답 원인은 개념부족, 계산실수, 문제오독, 시간부족 중 하나여야 합니다."),
    TWIN_PROBLEM_MISMATCH(HttpStatus.BAD_REQUEST, "동일 개념의 쌍둥이 문제로만 극복 인증을 진행할 수 있습니다."),

    // AI 서버 연동
    AI_SERVER_ERROR(HttpStatus.BAD_GATEWAY, "AI 서버 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."),
    AI_REPORT_NO_STUDY_DATA(HttpStatus.BAD_REQUEST, "최근 학습 기록이 없어 주간 리포트를 생성할 수 없습니다."),
    INVALID_IMAGE_FILE(HttpStatus.BAD_REQUEST, "JPG, PNG, WEBP 형식의 이미지 파일만 업로드할 수 있습니다.");
	
    private final HttpStatus status;
    private final String message;
}
