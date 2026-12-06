package com.ssafy.resolve.global.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 새 비밀번호 검증 (가입 · 비밀번호 변경).
 * - 공백만으로 된 비밀번호, 앞뒤 공백이 있는 비밀번호 거절
 * - 8~64자, UTF-8 기준 72바이트 이하 (BCrypt 제한)
 * null 과 빈 값(@NotBlank 기준, "" · "   ")은 통과시킨다. 필수 여부는 @NotBlank 등으로 따로 지정한다.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPasswordValidator.class)
public @interface ValidPassword {

    String message() default "비밀번호 형식이 올바르지 않습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
