package com.ssafy.resolve.domain.auth.dto;

/**
 * 인증번호를 보낸 결과.
 *
 * @param email     인증번호를 보낸 주소. 계정 복구에서는 가려서 내려간다. (예: us***@gmail.com)
 * @param expiresIn 인증번호 유효 시간(초)
 * @param resendIn  다시 받을 수 있을 때까지 남은 시간(초)
 */
public record EmailCodeResponse(String email, long expiresIn, long resendIn) {
}
