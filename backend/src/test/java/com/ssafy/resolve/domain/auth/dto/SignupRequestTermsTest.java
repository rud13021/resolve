package com.ssafy.resolve.domain.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 회원가입 약관 동의 검증. 동의하지 않았거나 값을 보내지 않으면 위반이 정확히 하나 나온다. */
class SignupRequestTermsTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static List<String> messages(Boolean termsAgreed) {
        SignupRequest request = new SignupRequest(
                "a@b.com", "user01", "password1", "이름", "닉네임", "고등학교", "졸업/기타", null, null, termsAgreed);
        return VALIDATOR.validate(request).stream().map(ConstraintViolation::getMessage).toList();
    }

    @Test
    void 동의하면_통과한다() {
        assertThat(messages(true)).isEmpty();
    }

    @Test
    void 동의하지_않으면_거절한다() {
        assertThat(messages(false)).containsExactly("이용약관과 개인정보 수집에 동의해 주세요.");
    }

    @Test
    void 값을_보내지_않아도_거절한다() {
        assertThat(messages(null)).containsExactly("이용약관과 개인정보 수집에 동의해 주세요.");
    }
}
