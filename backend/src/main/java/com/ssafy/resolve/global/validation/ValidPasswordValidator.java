package com.ssafy.resolve.global.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) {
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
        if (password.isBlank()) {
            return "비밀번호는 공백만으로 만들 수 없습니다.";
        }
        if (!password.equals(password.strip())) {
            return "비밀번호 앞뒤에는 공백을 넣을 수 없습니다.";
        }
        int length = password.codePointCount(0, password.length());
        if (length < PasswordPolicy.MIN_LENGTH || length > PasswordPolicy.MAX_LENGTH) {
            return "비밀번호는 8~64자로 입력해 주세요.";
        }
        if (PasswordPolicy.utf8Length(password) > PasswordPolicy.MAX_BYTES) {
            return "비밀번호가 너무 깁니다. (한글은 1자에 3바이트, 최대 72바이트)";
        }
        return null;
    }
}
