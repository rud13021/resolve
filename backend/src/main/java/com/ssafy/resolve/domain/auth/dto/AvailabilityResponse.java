package com.ssafy.resolve.domain.auth.dto;

/**
 * 이메일 · 닉네임 중복 확인 응답. available 이 true 면 가입 · 변경에 사용할 수 있다.
 */
public record AvailabilityResponse(boolean available) {
}
