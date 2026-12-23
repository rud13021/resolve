package com.ssafy.resolve.domain.auth.controller;

import com.ssafy.resolve.domain.auth.dto.AvailabilityResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeRequest;
import com.ssafy.resolve.domain.auth.dto.EmailCodeResponse;
import com.ssafy.resolve.domain.auth.dto.EmailCodeVerifyRequest;
import com.ssafy.resolve.domain.auth.dto.GoogleLoginRequest;
import com.ssafy.resolve.domain.auth.dto.GoogleLoginResponse;
import com.ssafy.resolve.domain.auth.dto.GoogleRestoreRequest;
import com.ssafy.resolve.domain.auth.dto.GoogleSignupRequest;
import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.PasswordResetRequest;
import com.ssafy.resolve.domain.auth.dto.RestoreRequest;
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.auth.service.AuthService;
import com.ssafy.resolve.domain.auth.service.GoogleAuthService;
import com.ssafy.resolve.domain.auth.service.PasswordResetService;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.global.auth.LoginMember;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "회원가입 · 로그인 · 로그아웃 (F1306, F1310)")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final GoogleAuthService googleAuthService;
    private final PasswordResetService passwordResetService;

    @Operation(summary = "이메일 중복 확인", description = "가입 전에 이메일을 쓸 수 있는지 확인합니다. 로그인 없이 호출할 수 있습니다.")
    @GetMapping("/check-email")
    public ApiResponse<AvailabilityResponse> checkEmail(@RequestParam String email) {
        return ApiResponse.ok(authService.checkEmail(email));
    }

    @Operation(summary = "아이디 중복 확인", description = "가입 전에 아이디를 쓸 수 있는지 확인합니다. 로그인 없이 호출할 수 있습니다.")
    @GetMapping("/check-login-id")
    public ApiResponse<AvailabilityResponse> checkLoginId(@RequestParam String loginId) {
        return ApiResponse.ok(authService.checkLoginId(loginId));
    }

    @Operation(summary = "닉네임 중복 확인",
            description = "닉네임을 쓸 수 있는지 확인합니다. 예약어는 사용할 수 없고, 로그인 상태면 본인의 현재 닉네임은 사용 가능으로 답합니다.")
    @GetMapping("/check-nickname")
    public ApiResponse<AvailabilityResponse> checkNickname(@RequestParam String nickname,
                                                           @LoginMember(required = false) Long loginMemberId) {
        return ApiResponse.ok(authService.checkNickname(nickname, loginMemberId));
    }

    @Operation(summary = "회원가입 인증번호 받기",
            description = "입력한 이메일로 6자리 인증번호를 보냅니다. 유효 5분, 같은 이메일로는 1분에 한 번(429). "
                    + "이미 가입한 이메일이면 409, 메일 설정 전이면 503.")
    @PostMapping("/email/send-code")
    public ApiResponse<EmailCodeResponse> sendSignupCode(@Valid @RequestBody EmailCodeRequest request) {
        return ApiResponse.ok(authService.sendSignupCode(request), "인증번호를 보냈습니다.");
    }

    @Operation(summary = "회원가입 인증번호 확인",
            description = "받은 인증번호를 확인합니다. 확인한 뒤 30분 안에 같은 이메일로 가입해야 합니다. 5회 틀리면 다시 받아야 합니다.")
    @PostMapping("/email/verify-code")
    public ApiResponse<Void> verifySignupCode(@Valid @RequestBody EmailCodeVerifyRequest request) {
        authService.verifySignupCode(request);
        return ApiResponse.ok(null, "이메일 인증이 완료되었습니다.");
    }

    @Operation(summary = "회원가입", description = "F1306 · 이메일 인증을 마친 이메일로만 가입할 수 있습니다. 이메일 · 아이디 · 닉네임은 중복될 수 없습니다.")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.ok(authService.signup(request), "회원가입이 완료되었습니다.");
    }

    @Operation(summary = "로그인", description = "F1310 · 이메일 또는 아이디로 로그인합니다. accessToken 과 회원 요약 정보를 반환합니다. "
            + "탈퇴한 계정이면 403 으로 답하며, POST /api/auth/restore 로 복구할 수 있습니다.")
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request), "로그인되었습니다.");
    }

    @Operation(summary = "탈퇴한 계정 복구 인증번호 받기",
            description = "로그인이 403(탈퇴한 계정)으로 답한 계정의 아이디(이메일) · 비밀번호를 다시 확인하고, 가입한 이메일로 인증번호를 보냅니다. "
                    + "응답의 email 은 가려진 주소입니다.")
    @PostMapping("/restore/send-code")
    public ApiResponse<EmailCodeResponse> sendRestoreCode(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.sendRestoreCode(request), "인증번호를 보냈습니다.");
    }

    @Operation(summary = "탈퇴한 계정 복구",
            description = "아이디(이메일) · 비밀번호와 메일로 받은 인증번호를 확인해 계정을 다시 활성화하고 로그인합니다. "
                    + "이전 기록이 그대로 돌아옵니다.")
    @PostMapping("/restore")
    public ApiResponse<LoginResponse> restore(@Valid @RequestBody RestoreRequest request) {
        return ApiResponse.ok(authService.restore(request), "계정이 복구되었습니다.");
    }

    @Operation(summary = "비밀번호 찾기 인증번호 받기",
            description = "F1310 · 가입한 이메일로 6자리 인증번호를 보냅니다. 유효 5분, 같은 이메일로는 1분에 한 번(429). "
                    + "가입하지 않은 이메일이면 404, Google 로 가입한 계정이면 400(둘 다 data.field=email), 메일 설정 전이면 503.")
    @PostMapping("/password-reset/send-code")
    public ApiResponse<EmailCodeResponse> sendPasswordResetCode(@Valid @RequestBody EmailCodeRequest request) {
        return ApiResponse.ok(passwordResetService.sendCode(request), "인증번호를 보냈습니다.");
    }

    @Operation(summary = "비밀번호 찾기 인증번호 확인",
            description = "받은 인증번호를 확인합니다. 확인한 뒤 10분 안에 같은 번호로 새 비밀번호를 설정해야 합니다. "
                    + "틀리면 400(data.field=code), 5회 틀리면 다시 받아야 합니다.")
    @PostMapping("/password-reset/verify-code")
    public ApiResponse<Void> verifyPasswordResetCode(@Valid @RequestBody EmailCodeVerifyRequest request) {
        passwordResetService.verifyCode(request);
        return ApiResponse.ok(null, "이메일 인증이 완료되었습니다.");
    }

    @Operation(summary = "비밀번호 재설정",
            description = "F1310 · 확인을 마친 인증번호와 새 비밀번호를 받아 비밀번호를 바꿉니다. 인증은 한 번만 쓸 수 있습니다. "
                    + "인증하지 않았거나 10분이 지났으면 400(EMAIL_NOT_VERIFIED, data.field=code). "
                    + "이미 발급된 accessToken 은 만료 전까지 유효합니다.")
    @PostMapping("/password-reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        passwordResetService.resetPassword(request);
        return ApiResponse.ok(null, "비밀번호가 변경되었습니다.");
    }

    @Operation(summary = "Google 로그인",
            description = "프론트의 Google 버튼이 돌려준 ID 토큰을 검증합니다. 이미 가입한 Google 계정이면 registered=true 와 로그인 정보를, "
                    + "처음이면 registered=false 와 가입에 쓸 이메일 · 이름을 반환합니다.")
    @PostMapping("/google")
    public ApiResponse<GoogleLoginResponse> googleLogin(@Valid @RequestBody GoogleLoginRequest request) {
        return ApiResponse.ok(googleAuthService.login(request.idToken()));
    }

    @Operation(summary = "Google 계정으로 회원가입",
            description = "ID 토큰과 닉네임 · 학교급 · 약관 동의를 받아 가입하고 바로 로그인합니다. 이메일은 ID 토큰에서 가져오며 비밀번호는 없습니다.")
    @PostMapping("/google/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<LoginResponse> googleSignup(@Valid @RequestBody GoogleSignupRequest request) {
        return ApiResponse.ok(googleAuthService.signup(request), "회원가입이 완료되었습니다.");
    }

    @Operation(summary = "탈퇴한 Google 계정 복구 인증번호 받기",
            description = "Google 로그인 응답이 withdrawn=true 였던 계정의 가입 이메일로 인증번호를 보냅니다. 응답의 email 은 가려진 주소입니다.")
    @PostMapping("/google/restore/send-code")
    public ApiResponse<EmailCodeResponse> sendGoogleRestoreCode(@Valid @RequestBody GoogleLoginRequest request) {
        return ApiResponse.ok(googleAuthService.sendRestoreCode(request.idToken()), "인증번호를 보냈습니다.");
    }

    @Operation(summary = "탈퇴한 Google 계정 복구",
            description = "Google ID 토큰과 메일로 받은 인증번호를 확인해 계정을 다시 활성화하고 로그인합니다. 이전 기록이 그대로 돌아옵니다.")
    @PostMapping("/google/restore")
    public ApiResponse<LoginResponse> googleRestore(@Valid @RequestBody GoogleRestoreRequest request) {
        return ApiResponse.ok(googleAuthService.restore(request), "계정이 복구되었습니다.");
    }

    /**
     * 서버는 토큰을 저장하지 않으므로(STATELESS) 클라이언트가 토큰을 폐기하면 로그아웃된다.
     * 서버 측 토큰 블랙리스트는 필요해지면 추가한다.
     */
    @Operation(summary = "로그아웃", description = "F1310 · 클라이언트는 저장된 accessToken 을 삭제합니다.")
    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        return ApiResponse.ok(null, "로그아웃되었습니다.");
    }
}
