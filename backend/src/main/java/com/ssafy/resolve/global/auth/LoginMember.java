package com.ssafy.resolve.global.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 로그인한 회원의 memberId(Long)가 주입된다.
 * 사용 예: public ApiResponse<?> getMe(@LoginMember Long memberId)
 * 로그인하지 않은 상태라면 401 을 응답한다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
}
