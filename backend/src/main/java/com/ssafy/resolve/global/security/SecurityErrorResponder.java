package com.ssafy.resolve.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.global.common.ApiResponse;
import com.ssafy.resolve.global.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Security 필터 단계의 401 / 403 을 공통 응답 포맷으로 내려준다.
 * (필터 단계 예외는 @RestControllerAdvice 까지 도달하지 않기 때문)
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        ErrorCode errorCode = request.getAttribute(JwtAuthenticationFilter.JWT_ERROR_ATTRIBUTE) != null
                ? ErrorCode.INVALID_TOKEN
                : ErrorCode.UNAUTHORIZED;
        write(response, errorCode);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(response, ErrorCode.FORBIDDEN);
    }

    /** 오류 응답을 쓴다. GlobalExceptionHandler 와 같이 codeExposed 인 오류는 data.code 를 함께 내려 준다. */
    public void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String code = errorCode.isCodeExposed() ? errorCode.name() : null;
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(errorCode.getMessage(), errorCode.getField(), code));
    }
}
