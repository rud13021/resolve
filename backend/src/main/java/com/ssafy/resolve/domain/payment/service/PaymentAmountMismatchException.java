package com.ssafy.resolve.domain.payment.service;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;

/** 주문을 FAILED 로 남긴 채 거절할 때만 쓴다. confirmOrder 가 이 예외로는 롤백하지 않는다. */
class PaymentAmountMismatchException extends BusinessException {

    PaymentAmountMismatchException() {
        super(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
    }
}