package com.ssafy.resolve.domain.auth.service;

import com.ssafy.resolve.domain.auth.dto.EmailCodeRequest;
import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeVerifyRequest;
import com.ssafy.resolve.domain.auth.dto.PasswordResetRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 찾기 (로그인 화면): 가입한 이메일로 인증번호 받기 → 번호 확인 → 새 비밀번호 설정.
 * AuthService 의 생성자를 바꾸지 않도록(기존 테스트가 직접 생성함) 따로 둔다.
 * 회원 상태(탈퇴 · 정지)로는 막지 않는다. 탈퇴 회원은 바꾼 비밀번호로 로그인하면 복구 흐름(403)을 타고,
 * 정지 회원은 로그인 단계에서 정지 안내를 받는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PasswordResetService {

    /** 인증을 마친 뒤 비밀번호를 바꿔야 하는 시간 */
    static final Duration RESET_WINDOW = Duration.ofMinutes(10);

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;

    /**
     * 가입한 이메일로 인증번호를 보낸다. 가입하지 않았으면 404, Google 가입(비밀번호 없음)이면 400.
     * 본인이 입력한 주소이므로 응답 email 은 가리지 않는다.
     */
    @Transactional
    public EmailCodeResponse sendCode(EmailCodeRequest request) {
        String email = request.email().strip();
        findResettableMember(email);
        CodeIssueResult result = emailVerificationService.issue(email, VerificationPurpose.PASSWORD_RESET);
        return new EmailCodeResponse(email, result.expiresIn(), result.resendIn());
    }

    /** 인증번호 확인. 틀린 횟수는 오류여도 저장되어야 하므로 BusinessException 으로는 롤백하지 않는다. */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verifyCode(EmailCodeVerifyRequest request) {
        emailVerificationService.verify(request.email().strip(), VerificationPurpose.PASSWORD_RESET, request.code());
    }

    /**
     * 새 비밀번호로 바꾼다. 앞 단계에서 확인한 번호를 함께 받아 다시 대조한다. (이메일만으로는 바꿀 수 없게)
     * 바꾼 뒤 인증을 지워 같은 번호로 두 번 바꾸지 못하게 한다.
     * 한계: 서버가 토큰을 저장하지 않으므로(STATELESS) 이미 발급된 accessToken 은 만료 전까지 그대로 유효하다.
     */
    @Transactional
    public void resetPassword(PasswordResetRequest request) {
        String email = request.email().strip();
        Member member = findResettableMember(email);
        if (!emailVerificationService.isVerifiedWithCode(email, VerificationPurpose.PASSWORD_RESET,
                request.code(), RESET_WINDOW)) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        memberMapper.updatePassword(member.getMemberId(), passwordEncoder.encode(request.newPassword()));
        emailVerificationService.consume(email, VerificationPurpose.PASSWORD_RESET);
    }

    /** 비밀번호로 로그인하는 회원만 찾는다. 없으면 404, Google 가입 회원이면 400 (둘 다 field=email) */
    private Member findResettableMember(String email) {
        Member member = memberMapper.findByEmail(email);
        if (member == null) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_EMAIL_NOT_FOUND);
        }
        if (!member.hasPassword()) {
            throw new BusinessException(ErrorCode.PASSWORD_RESET_GOOGLE_ACCOUNT);
        }
        return member;
    }
}
