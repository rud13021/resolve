package com.ssafy.resolve.global.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.member.dto.MemberUpdateRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** 비밀번호 검증 규칙 (QA 항목 A · F). DB 없이 Bean Validation 만으로 확인한다. */
class PasswordValidationTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static SignupRequest signup(String password, String name) {
        return new SignupRequest("a@b.com", "user01", password, name, "닉네임", "고등학교", null, null, null, true);
    }

    private static MemberUpdateRequest update(String newPassword) {
        return new MemberUpdateRequest(null, null, null, null, null, "current-pw", newPassword);
    }

    private static <T> List<String> passwordMessages(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .filter(v -> v.getPropertyPath().toString().toLowerCase().contains("password"))
                .map(ConstraintViolation::getMessage)
                .toList();
    }

    @Test
    void 가입_빈_비밀번호는_위반이_하나이고_메시지가_항상_같다() {
        assertThat(passwordMessages(VALIDATOR.validate(signup("", "이름"))))
                .containsExactly("비밀번호를 입력해 주세요.");

        // 수정 전에는 다른 필드 값(→ 해시)에 따라 먼저 나오는 메시지가 달라졌다.
        Set<String> messages = IntStream.range(0, 200)
                .mapToObj(i -> VALIDATOR.validate(signup("", "이름" + i)).iterator().next().getMessage())
                .collect(Collectors.toSet());
        assertThat(messages).containsExactly("비밀번호를 입력해 주세요.");
    }

    @Test
    void 가입_공백만_있는_비밀번호도_위반이_하나다() {
        assertThat(passwordMessages(VALIDATOR.validate(signup("        ", "이름"))))
                .containsExactly("비밀번호를 입력해 주세요.");
    }

    @Test
    void 수정_새_비밀번호를_빈_값으로_보내면_400_메시지가_하나다() {
        assertThat(passwordMessages(VALIDATOR.validate(update("")))).containsExactly("새 비밀번호를 입력해 주세요.");
        assertThat(passwordMessages(VALIDATOR.validate(update("   ")))).containsExactly("새 비밀번호를 입력해 주세요.");
    }

    @Test
    void 수정_새_비밀번호가_null_이면_검증을_통과한다() {
        assertThat(VALIDATOR.validate(update(null))).isEmpty();
    }

    @Test
    void NBSP_등_유니코드_공백도_앞뒤_공백으로_본다() {
        assertThat(passwordMessages(VALIDATOR.validate(signup(" password1", "이름"))))
                .containsExactly("비밀번호 앞뒤에는 공백을 넣을 수 없습니다.");
        assertThat(passwordMessages(VALIDATOR.validate(signup("password1　", "이름"))))
                .containsExactly("비밀번호 앞뒤에는 공백을 넣을 수 없습니다.");
        assertThat(passwordMessages(VALIDATOR.validate(signup("﻿password1", "이름"))))
                .containsExactly("비밀번호 앞뒤에는 공백을 넣을 수 없습니다.");
    }

    @Test
    void 유니코드_공백만으로_된_비밀번호는_공백만_메시지() {
        assertThat(passwordMessages(VALIDATOR.validate(signup(" ".repeat(8), "이름"))))
                .containsExactly("비밀번호는 공백만으로 만들 수 없습니다.");
        assertThat(passwordMessages(VALIDATOR.validate(update(" ".repeat(8)))))
                .containsExactly("비밀번호는 공백만으로 만들 수 없습니다.");
    }

    @Test
    void 중간_공백과_정상_비밀번호는_통과한다() {
        assertThat(VALIDATOR.validate(signup("pass word1", "이름"))).isEmpty();
        assertThat(VALIDATOR.validate(update("password1"))).isEmpty();
    }

    @Test
    void 길이와_바이트_제한() {
        assertThat(passwordMessages(VALIDATOR.validate(signup("short1", "이름"))))
                .containsExactly("비밀번호는 8~64자로 입력해 주세요.");
        assertThat(passwordMessages(VALIDATOR.validate(signup("가".repeat(25), "이름"))))
                .containsExactly("비밀번호가 너무 깁니다. 한글·이모지를 줄이거나 더 짧게 입력해 주세요.");
    }
}
