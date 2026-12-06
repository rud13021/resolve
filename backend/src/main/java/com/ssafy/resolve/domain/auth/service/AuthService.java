package com.ssafy.resolve.domain.auth.service;

import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import com.ssafy.resolve.global.security.JwtTokenProvider;
import com.ssafy.resolve.global.validation.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private static final int DEFAULT_DAILY_GOAL_COUNT = 5;

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    /** F1306 회원가입 — 이메일 · 닉네임 중복 검사 후 BCrypt 로 암호화해 저장 */
    @Transactional
    public MemberResponse signup(SignupRequest request) {
        if (memberMapper.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (Member.isReservedNickname(request.nickname())) {
            throw new BusinessException(ErrorCode.RESERVED_NICKNAME);
        }
        if (memberMapper.existsByNickname(request.nickname(), null)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        Member member = Member.builder()
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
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

        return MemberResponse.from(memberMapper.findById(member.getMemberId()));
    }

    /** F1310 로그인 — 탈퇴(INACTIVE) 계정은 차단 */
    public LoginResponse login(LoginRequest request) {
        // BCrypt 는 72바이트를 넘는 입력에 예외를 던지므로, 비교하지 않고 로그인 실패로 처리한다.
        if (!PasswordPolicy.isWithinBcryptLimit(request.password())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        Member member = memberMapper.findByEmail(request.email());
        if (member == null || !passwordEncoder.matches(request.password(), member.getPassword())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        if (!member.isActive()) {
            throw new BusinessException(ErrorCode.INACTIVE_MEMBER);
        }

        String accessToken = jwtTokenProvider.createAccessToken(member.getMemberId(), member.getRole());
        return LoginResponse.of(accessToken, jwtTokenProvider.getAccessTokenExpirationMs(),
                MemberResponse.from(member));
    }
}
