package com.ssafy.resolve.domain.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.member.dto.Member;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 가입 요청의 아이디(loginId) 규칙: 영문 소문자로 시작, 영문 소문자 · 숫자 · 밑줄, 4~20자 */
class SignupRequestLoginIdTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private Set<ConstraintViolation<SignupRequest>> validate(String loginId) {
        return validator.validate(new SignupRequest(
                "a@b.com", loginId, "Passw0rd!", "홍길동", "닉네임", "고등학교", null, null, null, true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"user", "user01", "a_b_c", "abcdefghij0123456789"})
    void 규칙에_맞는_아이디는_통과한다(String loginId) {
        assertThat(validate(loginId)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "abc",                      // 3자
            "abcdefghij01234567890",    // 21자
            "1user",                    // 숫자로 시작
            "_user",                    // 밑줄로 시작
            "User01",                   // 대문자
            "user-01",                  // 허용하지 않는 기호
            "user 01",                  // 공백
            "user@resolve.com",         // 이메일 형태 ('@' 는 로그인에서 이메일로 해석된다)
            "아이디입니다"})
    void 규칙에_맞지_않는_아이디는_loginId_필드_오류가_난다(String loginId) {
        Set<ConstraintViolation<SignupRequest>> violations = validate(loginId);

        assertThat(violations).hasSize(1);
        ConstraintViolation<SignupRequest> violation = violations.iterator().next();
        assertThat(violation.getPropertyPath().toString()).isEqualTo("loginId");
        assertThat(violation.getMessage()).isEqualTo(Member.LOGIN_ID_MESSAGE);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {""})
    void 아이디가_없으면_입력하라는_오류가_난다(String loginId) {
        assertThat(validate(loginId))
                .extracting(ConstraintViolation::getMessage)
                .contains("아이디를 입력해 주세요.");
    }

    @Test
    void 오류_응답의_필드_이름은_loginId_다() {
        assertThat(validate("AB")).allMatch(v -> v.getPropertyPath().toString().equals("loginId"));
    }
}
