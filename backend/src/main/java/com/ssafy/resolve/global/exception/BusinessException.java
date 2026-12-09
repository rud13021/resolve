package com.ssafy.resolve.global.exception;

import lombok.Getter;

/**
 * 서비스 로직에서 의도적으로 발생시키는 예외. GlobalExceptionHandler 가 ErrorCode 의 상태 코드로 응답한다.
 * 사용 예: throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
 * field 는 오류와 연결된 요청 필드 이름으로, 응답 data.field 로 내려간다. (기본값은 ErrorCode 에 적힌 필드)
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String field;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage(), errorCode.getField());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, errorCode.getField());
    }

    /** INVALID_INPUT 처럼 공용 에러 코드를 쓰면서 어느 필드의 문제인지 알려 줄 때 사용한다. */
    public BusinessException(ErrorCode errorCode, String message, String field) {
        super(message);
        this.errorCode = errorCode;
        this.field = field;
    }
}
