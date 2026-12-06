package com.ssafy.resolve.global.validation;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 비밀번호 공통 규칙.
 * - BCrypt 는 72바이트를 넘는 비밀번호를 거부(IllegalArgumentException)하므로 UTF-8 기준 72바이트까지만 허용한다.
 *   (한글은 1자에 3바이트, 이모지는 4바이트)
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_BYTES = 72;

    /**
     * 공백으로 보는 문자. 프론트 JS 의 trim() · \s 와 같은 집합이다.
     * (Java \s 는 ASCII 공백만, \p{Z} 는 NBSP(U+00A0) 등 유니코드 공백, U+FEFF 는 JS 가 공백으로 보는 BOM)
     */
    private static final String WHITESPACE = "[\\s\\p{Z}\\uFEFF]";
    private static final Pattern WHITESPACE_ONLY = Pattern.compile(WHITESPACE + "+");
    private static final Pattern LEADING_OR_TRAILING_WHITESPACE =
            Pattern.compile("^" + WHITESPACE + "|" + WHITESPACE + "$");

    private PasswordPolicy() {
    }

    public static boolean isWhitespaceOnly(String password) {
        return WHITESPACE_ONLY.matcher(password).matches();
    }

    public static boolean hasLeadingOrTrailingWhitespace(String password) {
        return LEADING_OR_TRAILING_WHITESPACE.matcher(password).find();
    }

    public static int utf8Length(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length;
    }

    /** BCrypt 로 비교 · 암호화할 수 있는 길이인지 (로그인 · 현재 비밀번호 확인에서 500 을 막기 위해 사용) */
    public static boolean isWithinBcryptLimit(String password) {
        return password != null && utf8Length(password) <= MAX_BYTES;
    }
}
