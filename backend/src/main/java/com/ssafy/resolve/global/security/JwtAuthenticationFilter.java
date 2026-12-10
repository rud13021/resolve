package com.ssafy.resolve.global.security;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer <accessToken> 헤더를 읽어 SecurityContext 에 인증 정보를 넣는다.
 * 토큰이 잘못된 경우 인증 없이 통과시키고, 인증이 필요한 API 라면 EntryPoint 가 401 을 응답한다.
 * 토큰이 유효해도 그 회원이 관리자에게 정지(SUSPENDED)됐으면 바로 403 SUSPENDED_ACCOUNT 로 응답한다.
 * (정지 전에 받은 토큰도 막기 위해 요청마다 회원 상태를 조회한다. 없는 회원 · 탈퇴 회원은 지금처럼 각 API 가 처리한다)
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String JWT_ERROR_ATTRIBUTE = "jwtError";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final MemberMapper memberMapper;
    private final SecurityErrorResponder securityErrorResponder;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                Authentication authentication = jwtTokenProvider.getAuthentication(token);
                if (isSuspended(authentication)) {
                    SecurityContextHolder.clearContext();
                    securityErrorResponder.write(response, ErrorCode.SUSPENDED_ACCOUNT);
                    return;
                }
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
                request.setAttribute(JWT_ERROR_ATTRIBUTE, true);
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isSuspended(Authentication authentication) {
        if (!(authentication.getPrincipal() instanceof LoginMemberPrincipal principal)) {
            return false;
        }
        return Member.STATUS_SUSPENDED.equals(memberMapper.findStatusById(principal.memberId()));
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
