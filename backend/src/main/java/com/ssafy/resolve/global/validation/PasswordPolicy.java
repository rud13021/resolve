package com.ssafy.resolve.global.validation;

import java.nio.charset.StandardCharsets;

/**
 * 비밀번호 공통 규칙.
 * - BCrypt 는 72바이트를 넘는 비밀번호를 거부(IllegalArgumentException)하므로 UTF-8 기준 72바이트까지만 허용한다.
 *   (한글은 1자에 3바이트, 이모지는 4바이트)
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static int utf8Length(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length;
    }

    /** BCrypt 로 비교 · 암호화할 수 있는 길이인지 (로그인 · 현재 비밀번호 확인에서 500 을 막기 위해 사용) */
    public static boolean isWithinBcryptLimit(String password) {
        return password != null && utf8Length(password) <= MAX_BYTES;
    }
}
