package com.ssafy.resolve.global.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 로그인한 회원의 memberId(Long)가 주입된다.
 * 사용 예: public ApiResponse<?> getMe(@LoginMember Long memberId)
 * - required = true (기본): 로그인하지 않았으면 401
 * - required = false: 로그인하지 않았으면 null (로그인 없이도 볼 수 있는 API 에서 사용)
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
    boolean required() default true;
}
