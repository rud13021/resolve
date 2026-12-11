package com.ssafy.resolve.domain.auth.service;

import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.GoogleLoginResponse;
import com.ssafy.resolve.domain.auth.dto.GoogleRestoreRequest;
import com.ssafy.resolve.domain.auth.dto.GoogleSignupRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.google.GoogleProfile;
import com.ssafy.resolve.domain.auth.google.GoogleTokenVerifier;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Google 계정으로 로그인 · 회원가입.
 * 프론트가 받은 Google ID 토큰을 검증한 뒤, 일반 로그인과 같은 우리 accessToken 을 발급한다.
 *
 * 같은 이메일의 기존(이메일 · 비밀번호) 계정에는 자동으로 연결하지 않는다.
 * 우리 서비스는 가입할 때 이메일 소유를 확인하지 않으므로, 남의 이메일로 미리 가입해 둔 계정에
 * 진짜 주인의 Google 로그인이 연결되면 계정을 가로챌 수 있기 때문이다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GoogleAuthService {

    private static final int NAME_MAX_LENGTH = 50;

    private final MemberMapper memberMapper;
    private final JwtTokenProvider jwtTokenProvider;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final EmailVerificationService emailVerificationService;

    /**
     * 이미 가입한 Google 계정이면 로그인시키고, 처음이면 가입에 쓸 프로필(이메일 · 이름)을 돌려준다.
     * 탈퇴한 Google 계정이면 로그인시키지 않고 withdrawn = true 로 알려 준다. (복구는 sendRestoreCode → restore)
     * 관리자가 정지한 계정이면 SUSPENDED_ACCOUNT(403) 로 거절한다. (Google 이 본인임을 확인해 준 뒤라 알려 준다)
     */
    public GoogleLoginResponse login(String idToken) {
        GoogleProfile profile = verify(idToken);

        Member member = memberMapper.findByProvider(Member.PROVIDER_GOOGLE, profile.subject());
        if (member != null) {
            AuthService.rejectIfSuspended(member);
            if (!member.isActive()) {
                return GoogleLoginResponse.withdrawn(member.getEmail(), member.getName());
            }
            return GoogleLoginResponse.registered(toLoginResponse(member));
        }

        rejectIfEmailTaken(profile.email());
        return GoogleLoginResponse.notRegistered(profile.email(), truncate(profile.name()));
    }

    /**
     * 탈퇴한 Google 계정 복구 인증번호를 가입한 이메일로 보낸다. Google ID 토큰으로 계정을 찾는다.
     * 응답의 이메일은 이메일 · 비밀번호 계정 복구와 같이 가려서 내려 준다.
     */
    @Transactional
    public EmailCodeResponse sendRestoreCode(String idToken) {
        Member member = findGoogleMember(idToken);
        AuthService.rejectIfSuspended(member);
        if (member.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_ALREADY_ACTIVE);
        }
        CodeIssueResult result = emailVerificationService.issue(member.getEmail(), VerificationPurpose.RESTORE);
        return new EmailCodeResponse(AuthService.maskEmail(member.getEmail()), result.expiresIn(), result.resendIn());
    }

    /**
     * 탈퇴한 Google 계정을 복구하고 로그인시킨다. 본인 확인은 Google ID 토큰과, 가입한 이메일로 받은 인증번호로 한다.
     * 탈퇴는 상태만 바꾸므로(Soft Delete) ACTIVE 로 되돌리면 닉네임 · 학습 기록 · 글 · 팔로우가 그대로 돌아온다.
     * 이미 활성 상태인 계정이면 그대로 로그인시킨다. (복구 요청이 두 번 온 경우)
     * 인증번호 틀린 횟수는 오류여도 저장해야 하므로 BusinessException 으로는 롤백하지 않는다. (상태 변경은 인증 뒤에만 일어남)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResponse restore(GoogleRestoreRequest request) {
        Member member = findGoogleMember(request.idToken());
        AuthService.rejectIfSuspended(member);
        if (!member.isActive()) {
            emailVerificationService.verify(member.getEmail(), VerificationPurpose.RESTORE, request.code());
            memberMapper.updateStatus(member.getMemberId(), Member.STATUS_ACTIVE);
            emailVerificationService.consume(member.getEmail(), VerificationPurpose.RESTORE);
            member = memberMapper.findById(member.getMemberId());
            AuthService.rejectIfSuspended(member);
        }
        return toLoginResponse(member);
    }

    /** ID 토큰을 검증하고 가입한 Google 회원을 찾는다. 가입한 적 없으면 404 */
    private Member findGoogleMember(String idToken) {
        GoogleProfile profile = verify(idToken);
        Member member = memberMapper.findByProvider(Member.PROVIDER_GOOGLE, profile.subject());
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return member;
    }

    /** Google 계정으로 가입하고 바로 로그인시킨다. 비밀번호는 저장하지 않는다. */
    @Transactional
    public LoginResponse signup(GoogleSignupRequest request) {
        GoogleProfile profile = verify(request.idToken());

        if (memberMapper.findByProvider(Member.PROVIDER_GOOGLE, profile.subject()) != null) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        rejectIfEmailTaken(profile.email());
        if (Member.isReservedNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.RESERVED_NICKNAME);
        }
        if (memberMapper.existsByNickname(request.nickname(), null)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        Member member = Member.builder()
                .email(profile.email())
                .password(null)
                .provider(Member.PROVIDER_GOOGLE)
                .providerId(profile.subject())
                .name(request.name())
                .nickname(request.nickname())
                .schoolLevel(request.schoolLevel())
                .grade(request.grade())
                .targetLevel(request.targetLevel())
                .dailyGoalCount(request.dailyGoalCount() != null
                        ? request.dailyGoalCount() : AuthService.DEFAULT_DAILY_GOAL_COUNT)
                .role(Member.ROLE_USER)
                .status(Member.STATUS_ACTIVE)
                .build();
        memberMapper.insert(member);

        return toLoginResponse(memberMapper.findById(member.getMemberId()));
    }

    private GoogleProfile verify(String idToken) {
        GoogleProfile profile = googleTokenVerifier.verify(idToken);
        if (!profile.emailVerified()) {
            throw new BusinessException(ErrorCode.GOOGLE_EMAIL_NOT_VERIFIED);
        }
        return profile;
    }

    /**
     * 같은 이메일로 이미 가입한 계정이 있으면 막는다. (자동으로 연결하지 않는다)
     * 그 계정이 탈퇴한 이메일 · 비밀번호 계정이면, Google 이 이 이메일의 주인임을 확인해 줬으므로
     * 탈퇴 사실과 복구 방법(이메일로 로그인)을 알려 준다. → WITHDRAWN_PASSWORD_ACCOUNT
     * (verify() 가 이메일 미확인 Google 계정을 먼저 거절하므로 여기 오는 email 은 확인된 주소다)
     */
    private void rejectIfEmailTaken(String email) {
        Member existing = memberMapper.findByEmail(email);
        if (existing == null) {
            return;
        }
        // 정지된 계정도 "탈퇴" 가 아니므로 이미 가입된 계정으로 안내한다. (그 계정으로 로그인하면 정지 안내를 받는다)
        if (!existing.isWithdrawn()) {
            throw new BusinessException(ErrorCode.EMAIL_REGISTERED_WITH_PASSWORD);
        }
        throw new BusinessException(existing.hasPassword()
                ? ErrorCode.WITHDRAWN_PASSWORD_ACCOUNT
                : ErrorCode.INACTIVE_MEMBER);
    }

    private LoginResponse toLoginResponse(Member member) {
        String accessToken = jwtTokenProvider.createAccessToken(member.getMemberId(), member.getRole());
        return LoginResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(),
                MemberResponse.from(member));
    }

    /** Google 이름이 우리 제한(50자)보다 길면 잘라서 가입 폼에 채워 준다. */
    private String truncate(String name) {
        if (name == null) {
            return "";
        }
        return name.length() > NAME_MAX_LENGTH ? name.substring(0, NAME_MAX_LENGTH) : name;
    }
}
