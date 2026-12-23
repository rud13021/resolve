package com.ssafy.resolve.domain.auth.verification;

/** 이메일 인증번호의 용도. DB 의 email_verification.purpose 에 이름 그대로 저장한다. */
public enum VerificationPurpose {

    SIGNUP("회원가입"),
    RESTORE("계정 복구"),
    PASSWORD_RESET("비밀번호 재설정");

    /** 메일 제목 · 본문에 쓰는 이름 */
    private final String label;

    VerificationPurpose(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
