package com.ssafy.resolve.global.exception;

import lombok.Getter;

/**
 * 서비스 로직에서 의도적으로 발생시키는 예외. GlobalExceptionHandler 가 ErrorCode 의 상태 코드로 응답한다.
 * 사용 예: throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
 * field 는 오류와 연결된 요청 필드 이름으로, 응답 data.field 로 내려간다. (기본값은 ErrorCode 에 적힌 필드)
 * reason 은 오류에 덧붙이는 사유로, 응답 data.reason 으로 내려간다. (예: 정지 사유. 없으면 null)
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String field;
    private final String reason;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage(), errorCode.getField());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, errorCode.getField());
    }

    /** INVALID_INPUT 처럼 공용 에러 코드를 쓰면서 어느 필드의 문제인지 알려 줄 때 사용한다. */
    public BusinessException(ErrorCode errorCode, String message, String field) {
        this(errorCode, message, field, null);
    }

    private BusinessException(ErrorCode errorCode, String message, String field, String reason) {
        super(message);
        this.errorCode = errorCode;
        this.field = field;
        this.reason = reason;
    }

    /** 응답 data.reason 에 사유를 덧붙인다. 예: 정지된 계정의 로그인 → 정지 사유 */
    public static BusinessException withReason(ErrorCode errorCode, String reason) {
        return new BusinessException(errorCode, errorCode.getMessage(), errorCode.getField(), reason);
    }
}
