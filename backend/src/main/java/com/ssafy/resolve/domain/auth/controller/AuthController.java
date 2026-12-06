package com.ssafy.resolve.domain.auth.controller;

import com.ssafy.resolve.domain.auth.dto.LoginRequest;
import com.ssafy.resolve.domain.auth.dto.LoginResponse;
import com.ssafy.resolve.domain.auth.dto.SignupRequest;
import com.ssafy.resolve.domain.auth.service.AuthService;
import com.ssafy.resolve.domain.member.dto.MemberResponse;
import com.ssafy.resolve.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "회원가입 · 로그인 · 로그아웃 (F1306, F1310)")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "회원가입", description = "F1306 · 이메일과 닉네임은 중복될 수 없습니다.")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ApiResponse.ok(authService.signup(request), "회원가입이 완료되었습니다.");
    }

    @Operation(summary = "로그인", description = "F1310 · accessToken 과 회원 요약 정보를 반환합니다.")
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request), "로그인되었습니다.");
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
