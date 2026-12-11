package com.ssafy.resolve.domain.auth.service;

import com.ssafy.resolve.domain.auth.dto.AvailabilityResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeRequest;
import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeVerifyRequest;
import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.RestoreRequest;
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService;
import com.ssafy.resolve.domain.auth.verification.EmailVerificationService.CodeIssueResult;
import com.ssafy.resolve.domain.auth.verification.VerificationPurpose;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import com.ssafy.resolve.global.validation.PasswordPolicy;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    static final int DEFAULT_DAILY_GOAL_COUNT = 5;

    /** 중복 확인용 이메일 형식 (프론트 constants/member.js 의 EMAIL_PATTERN 과 같은 규칙) */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int EMAIL_MAX_LENGTH = 100;
    private static final Pattern LOGIN_ID_PATTERN = Pattern.compile(Member.LOGIN_ID_REGEX);
    private static final int NICKNAME_MIN_LENGTH = 2;
    private static final int NICKNAME_MAX_LENGTH = 20;

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailVerificationService emailVerificationService;

    /** 이메일 중복 확인 (가입 폼에서 제출 전에 호출). 형식이 틀리면 400. */
    public AvailabilityResponse checkEmail(String email) {
        String value = email == null ? "" : email.strip();
        if (value.length() > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.matcher(value).matches()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이메일 형식이 올바르지 않습니다.", "email");
        }
        return new AvailabilityResponse(!memberMapper.existsByEmail(value));
    }

    /** 아이디 중복 확인 (가입 폼에서 제출 전에 호출). 규칙에 맞지 않으면 400. */
    public AvailabilityResponse checkLoginId(String loginId) {
        String value = loginId == null ? "" : loginId.strip();
        if (!LOGIN_ID_PATTERN.matcher(value).matches()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Member.LOGIN_ID_MESSAGE, "loginId");
        }
        return new AvailabilityResponse(!memberMapper.existsByLoginId(value));
    }

    /**
     * 닉네임 중복 확인 (가입 · 내 정보 수정). 예약어는 사용할 수 없는 것으로 답한다.
     * @param loginMemberId 로그인 상태면 본인 닉네임은 중복으로 보지 않는다. 비로그인이면 null
     */
    public AvailabilityResponse checkNickname(String nickname, Long loginMemberId) {
        String value = nickname == null ? "" : nickname.strip();
        if (value.length() < NICKNAME_MIN_LENGTH || value.length() > NICKNAME_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "닉네임은 2~20자로 입력해 주세요.", "nickname");
        }
        if (Member.isReservedNickname(value)) {
            return new AvailabilityResponse(false);
        }
        return new AvailabilityResponse(!memberMapper.existsByNickname(value, loginMemberId));
    }

    /** 회원가입 인증번호를 메일로 보낸다. 이미 가입한 이메일이면 보내지 않고 409. */
    @Transactional
    public EmailCodeResponse sendSignupCode(EmailCodeRequest request) {
        String email = request.email().strip();
        if (memberMapper.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        CodeIssueResult result = emailVerificationService.issue(email, VerificationPurpose.SIGNUP);
        return new EmailCodeResponse(email, result.expiresIn(), result.resendIn());
    }

    /** 회원가입 인증번호 확인. 맞으면 30분 안에 그 이메일로 가입할 수 있다. (틀린 횟수는 오류여도 저장) */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verifySignupCode(EmailCodeVerifyRequest request) {
        emailVerificationService.verify(request.email().strip(), VerificationPurpose.SIGNUP, request.code());
    }

    /**
     * F1306 회원가입 — 이메일 인증 확인, 이메일 · 아이디 · 닉네임 중복 검사 후 BCrypt 로 암호화해 저장.
     * 쓴 인증은 지워서 같은 인증으로 두 번 가입하지 못하게 한다.
     */
    @Transactional
    public MemberResponse signup(SignupRequest request) {
        if (memberMapper.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (memberMapper.existsByLoginId(request.loginId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        if (Member.isReservedNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.RESERVED_NICKNAME);
        }
        if (memberMapper.existsByNickname(request.nickname(), null)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        if (!emailVerificationService.isRecentlyVerified(request.email(), VerificationPurpose.SIGNUP)) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }

        Member member = Member.builder()
                .email(request.email())
                .loginId(request.loginId())
                .password(passwordEncoder.encode(request.password()))
                .provider(Member.PROVIDER_LOCAL)
                .name(request.name())
                .nickname(request.nickname())
                .schoolLevel(request.schoolLevel())
                .grade(request.grade())
                .targetLevel(request.targetLevel())
                .dailyGoalCount(request.dailyGoalCount() != null ? request.dailyGoalCount() : DEFAULT_DAILY_GOAL_COUNT)
                .role(Member.ROLE_USER)
                .status(Member.STATUS_ACTIVE)
                .build();
        memberMapper.insert(member);
        emailVerificationService.consume(request.email(), VerificationPurpose.SIGNUP);

        return MemberResponse.from(memberMapper.findById(member.getMemberId()));
    }

    /**
     * F1310 로그인 — 이메일 또는 아이디로 로그인.
     * 관리자가 정지한 계정은 SUSPENDED_ACCOUNT(403), 탈퇴(INACTIVE) 계정은 WITHDRAWN_MEMBER(403) 로 알려 준다. (복구는 restore)
     * 비밀번호가 맞은 뒤에만 알려 주므로, 남의 계정이 정지 · 탈퇴했는지는 알아낼 수 없다.
     */
    public LoginResponse login(LoginRequest request) {
        Member member = authenticate(request);
        rejectIfSuspended(member);
        if (!member.isActive()) {
            throw new BusinessException(ErrorCode.WITHDRAWN_MEMBER);
        }
        return toLoginResponse(member);
    }

    /**
     * 탈퇴 계정 복구 인증번호를 가입한 이메일로 보낸다. 아이디(이메일) · 비밀번호가 맞아야 보낸다.
     * 응답의 이메일은 가려서 내려 준다. (아이디로 요청한 경우 전체 주소를 알려 주지 않기 위해)
     */
    @Transactional
    public EmailCodeResponse sendRestoreCode(LoginRequest request) {
        Member member = authenticate(request);
        rejectIfSuspended(member);
        if (member.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_ALREADY_ACTIVE);
        }
        CodeIssueResult result = emailVerificationService.issue(member.getEmail(), VerificationPurpose.RESTORE);
        return new EmailCodeResponse(maskEmail(member.getEmail()), result.expiresIn(), result.resendIn());
    }

    /**
     * 탈퇴한 이메일 · 비밀번호 계정을 복구하고 로그인시킨다.
     * 본인 확인은 아이디(이메일) · 비밀번호와, 가입한 이메일로 받은 인증번호로 한다.
     * 탈퇴는 상태만 바꾸므로(Soft Delete) ACTIVE 로 되돌리면 닉네임 · 학습 기록 · 글 · 팔로우가 그대로 돌아온다.
     * 이미 활성 상태인 계정이면 그대로 로그인시킨다. (복구 요청이 두 번 온 경우)
     * 관리자가 정지한 계정은 복구로 풀 수 없다. (SUSPENDED_ACCOUNT, 비밀번호가 맞은 뒤에만 알려 줌)
     * 인증번호 틀린 횟수는 오류여도 저장해야 하므로 BusinessException 으로는 롤백하지 않는다. (상태 변경은 인증 뒤에만 일어남)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResponse restore(RestoreRequest request) {
        Member member = authenticate(request.toLoginRequest());
        rejectIfSuspended(member);
        if (!member.isActive()) {
            emailVerificationService.verify(member.getEmail(), VerificationPurpose.RESTORE, request.code());
            memberMapper.updateStatus(member.getMemberId(), Member.STATUS_ACTIVE);
            emailVerificationService.consume(member.getEmail(), VerificationPurpose.RESTORE);
            member = memberMapper.findById(member.getMemberId());
            // 확인하는 사이 관리자가 정지했으면 updateStatus 가 바꾸지 않으므로(정지 회원 제외) 다시 확인한다.
            rejectIfSuspended(member);
        }
        return toLoginResponse(member);
    }

    /**
     * 관리자가 정지한 계정이면 거절한다. 본인 확인(비밀번호 · Google 토큰)이 끝난 뒤에만 부른다.
     * 본인임이 확인됐으므로 정지 사유를 응답 data.reason 으로 알려 준다.
     */
    static void rejectIfSuspended(Member member) {
        if (member.isSuspended()) {
            throw BusinessException.withReason(ErrorCode.SUSPENDED_ACCOUNT, member.getSuspendedReason());
        }
    }

    /** user@gmail.com → us***@gmail.com (앞 두 글자만 보여 준다. 한 글자면 한 글자) */
    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = email.substring(0, at);
        return local.substring(0, Math.min(2, local.length())) + "***" + email.substring(at);
    }

    /** 아이디(이메일) · 비밀번호가 맞는 회원을 찾는다. 탈퇴 여부는 보지 않는다. 틀리면 LOGIN_FAILED */
    private Member authenticate(LoginRequest request) {
        // BCrypt 는 72바이트를 넘는 입력에 예외를 던지므로, 비교하지 않고 로그인 실패로 처리한다.
        if (!PasswordPolicy.isWithinBcryptLimit(request.password())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        Member member = findByIdentifier(request.identifier());
        // Google 로 가입한 회원은 비밀번호가 없으므로 비밀번호 로그인은 항상 실패한다.
        if (member == null || !member.hasPassword()
                || !passwordEncoder.matches(request.password(), member.getPassword())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        return member;
    }

    private LoginResponse toLoginResponse(Member member) {
        String accessToken = jwtTokenProvider.createAccessToken(member.getMemberId(), member.getRole());
        return LoginResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(),
                MemberResponse.from(member));
    }

    /** '@' 가 있으면 이메일, 없으면 아이디로 찾는다. (아이디 규칙이 '@' 를 허용하지 않아 겹치지 않는다) */
    private Member findByIdentifier(String identifier) {
        String value = identifier.strip();
        if (value.contains("@")) {
            return memberMapper.findByEmail(value);
        }
        // 아이디는 소문자로만 저장하므로 대문자로 입력해도 같은 아이디로 본다.
        return memberMapper.findByLoginId(value.toLowerCase(Locale.ROOT));
    }
}
