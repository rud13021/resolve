package com.ssafy.resolve.global.exception;

import lombok.Getter;

/**
 * 서비스 로직에서 의도적으로 발생시키는 예외. GlobalExceptionHandler 가 ErrorCode 의 상태 코드로 응답한다.
 * 사용 예: throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
