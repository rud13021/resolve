package com.ssafy.resolve.global.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        // null · 빈 값(@NotBlank 기준)은 통과시킨다. 필수 여부는 @NotBlank 등 다른 제약이 맡아,
        // 같은 입력에 위반이 두 개 생겨 어떤 메시지가 나갈지 정해지지 않는 일을 막는다.
        if (password == null || password.trim().isEmpty()) {
            return true;
        }
        String message = violation(password);
        if (message == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }

    private String violation(String password) {
        if (PasswordPolicy.isWhitespaceOnly(password)) {
            return "비밀번호는 공백만으로 만들 수 없습니다.";
        }
        if (PasswordPolicy.hasLeadingOrTrailingWhitespace(password)) {
            return "비밀번호 앞뒤에는 공백을 넣을 수 없습니다.";
        }
        int length = password.codePointCount(0, password.length());
        if (length < PasswordPolicy.MIN_LENGTH || length > PasswordPolicy.MAX_LENGTH) {
            return "비밀번호는 8~64자로 입력해 주세요.";
        }
        if (PasswordPolicy.utf8Length(password) > PasswordPolicy.MAX_BYTES) {
            return "비밀번호가 너무 깁니다. 한글·이모지를 줄이거나 더 짧게 입력해 주세요.";
        }
        return null;
    }
}
