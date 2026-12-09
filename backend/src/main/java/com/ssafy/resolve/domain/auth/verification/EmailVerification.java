package com.ssafy.resolve.domain.auth.verification;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** email_verification 테이블 한 행. 인증번호 원문은 없고 SHA-256 해시만 가진다. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailVerification {

    private Long verificationId;
    private String email;
    private VerificationPurpose purpose;
    private String codeHash;
    private int attemptCount;
    private LocalDateTime expiresAt;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;

    public boolean isVerified() {
        return verifiedAt != null;
    }
}
