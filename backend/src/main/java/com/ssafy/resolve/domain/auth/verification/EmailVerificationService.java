package com.ssafy.resolve.domain.auth.verification;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이메일 인증번호 발급 · 확인 (회원가입 · 탈퇴 계정 복구 · 비밀번호 재설정).
 * - 6자리 숫자, 유효 5분, 5회 틀리면 무효. 같은 이메일 · 용도로는 1분에 한 번만 보낸다.
 * - 새 번호를 보내면 이전 번호는 지운다. (가장 최근 1건만 유효)
 * - 원문은 저장하지 않고 SHA-256 해시만 저장한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmailVerificationService {

    public static final Duration CODE_TTL = Duration.ofMinutes(5);
    public static final Duration RESEND_INTERVAL = Duration.ofMinutes(1);
    /** 인증을 마친 뒤 가입을 끝내야 하는 시간 */
    public static final Duration VERIFIED_TTL = Duration.ofMinutes(30);
    public static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationMapper verificationMapper;
    private final VerificationMailSender mailSender;
    private final Clock clock;

    /** 인증번호를 만들어 메일로 보낸다. 메일 발송이 실패하면 저장한 번호도 되돌린다. */
    @Transactional
    public CodeIssueResult issue(String email, VerificationPurpose purpose) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailVerification latest = verificationMapper.findLatest(email, purpose);
        if (latest != null && latest.getCreatedAt().plus(RESEND_INTERVAL).isAfter(now)) {
            long waitSeconds = Math.max(1, Duration.between(now, latest.getCreatedAt().plus(RESEND_INTERVAL)).toSeconds());
            throw new BusinessException(ErrorCode.EMAIL_CODE_TOO_SOON,
                    "인증번호를 방금 보냈습니다. " + waitSeconds + "초 뒤에 다시 받을 수 있습니다.");
        }

        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        verificationMapper.deleteByEmailAndPurpose(email, purpose);
        verificationMapper.insert(EmailVerification.builder()
                .email(email)
                .purpose(purpose)
                .codeHash(hash(code))
                .attemptCount(0)
                .expiresAt(now.plus(CODE_TTL))
                .createdAt(now)
                .build());
        mailSender.sendCode(email, purpose, code, CODE_TTL.toMinutes());
        return new CodeIssueResult(CODE_TTL.toSeconds(), RESEND_INTERVAL.toSeconds());
    }

    /**
     * 인증번호를 확인하고 인증 완료로 표시한다. 이미 인증한 번호면 그대로 통과한다.
     * 틀린 횟수는 오류를 던져도 저장되어야 하므로 BusinessException 으로는 롤백하지 않는다.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verify(String email, VerificationPurpose purpose, String code) {
        EmailVerification latest = verificationMapper.findLatest(email, purpose);
        if (latest == null) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_NOT_REQUESTED);
        }
        if (latest.isVerified()) {
            return;
        }
        if (!latest.getExpiresAt().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_EXPIRED);
        }
        if (latest.getAttemptCount() >= MAX_ATTEMPTS) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_ATTEMPTS_EXCEEDED);
        }
        if (!MessageDigest.isEqual(hash(code).getBytes(StandardCharsets.US_ASCII),
                latest.getCodeHash().getBytes(StandardCharsets.US_ASCII))) {
            verificationMapper.increaseAttemptCount(latest.getVerificationId());
            int remaining = MAX_ATTEMPTS - latest.getAttemptCount() - 1;
            if (remaining <= 0) {
                throw new BusinessException(ErrorCode.EMAIL_CODE_ATTEMPTS_EXCEEDED);
            }
            throw new BusinessException(ErrorCode.EMAIL_CODE_MISMATCH,
                    "인증번호가 일치하지 않습니다. (남은 횟수 " + remaining + "회)");
        }
        verificationMapper.markVerified(latest.getVerificationId(), LocalDateTime.now(clock));
    }

    /** 최근에(30분 안에) 인증을 마친 이메일인지 */
    public boolean isRecentlyVerified(String email, VerificationPurpose purpose) {
        EmailVerification latest = verificationMapper.findLatest(email, purpose);
        return latest != null && latest.isVerified()
                && latest.getVerifiedAt().plus(VERIFIED_TTL).isAfter(LocalDateTime.now(clock));
    }

    /**
     * 가장 최근 번호를 인증했고(verify 통과), 인증한 지 within 이 지나지 않았고, 보낸 번호가 그 번호와 같은지.
     * isRecentlyVerified 는 이메일만 보므로, 이메일만 아는 남이 결과를 쓸 수 있는 곳(비밀번호 재설정)에서는 번호까지 다시 대조한다.
     * 이미 verify 에서 확인한 번호를 다시 맞춰 보는 용도라 틀린 횟수는 올리지 않는다.
     */
    public boolean isVerifiedWithCode(String email, VerificationPurpose purpose, String code, Duration within) {
        EmailVerification latest = verificationMapper.findLatest(email, purpose);
        if (latest == null || !latest.isVerified()
                || !latest.getVerifiedAt().plus(within).isAfter(LocalDateTime.now(clock))) {
            return false;
        }
        return MessageDigest.isEqual(hash(code).getBytes(StandardCharsets.US_ASCII),
                latest.getCodeHash().getBytes(StandardCharsets.US_ASCII));
    }

    /** 인증을 쓰고 난 뒤(가입 · 복구 · 비밀번호 재설정 완료) 지운다. 같은 인증을 두 번 쓰지 못하게 한다. */
    @Transactional
    public void consume(String email, VerificationPurpose purpose) {
        verificationMapper.deleteByEmailAndPurpose(email, purpose);
    }

    static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 을 사용할 수 없습니다.", e);
        }
    }

    /** @param expiresIn 인증번호 유효 시간(초) @param resendIn 다시 받을 수 있을 때까지(초) */
    public record CodeIssueResult(long expiresIn, long resendIn) {
    }
}
