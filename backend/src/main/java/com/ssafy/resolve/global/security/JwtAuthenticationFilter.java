package com.ssafy.resolve.global.security;

import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberAuthStatus;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import com.ssafy.resolve.global.exception.ErrorCode;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer <accessToken> 헤더를 읽어 SecurityContext 에 인증 정보를 넣는다.
 * 토큰이 잘못된 경우 인증 없이 통과시키고, 인증이 필요한 API 라면 EntryPoint 가 401 을 응답한다.
 *
 * 토큰이 유효해도 요청마다 DB 에서 회원 상태 · 역할을 한 번 조회해 판단한다. (토큰 발급 뒤의 변화를 바로 반영하기 위해)
 * - 없는 회원 · 탈퇴(INACTIVE): 인증하지 않은 요청으로 처리한다. 보호된 API 는 401(INVALID_TOKEN) 이 된다.
 * - 정지(SUSPENDED): 바로 403 SUSPENDED_ACCOUNT 로 응답한다.
 * - 활성(ACTIVE): 권한은 토큰의 role 이 아니라 DB 의 role 로 만든다. (관리자 권한 회수 · 부여가 기존 토큰에도 반영됨)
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
                Authentication tokenAuthentication = jwtTokenProvider.getAuthentication(token);
                if (tokenAuthentication.getPrincipal() instanceof LoginMemberPrincipal principal) {
                    MemberAuthStatus current = memberMapper.findAuthStatusById(principal.memberId());
                    if (current != null && Member.STATUS_SUSPENDED.equals(current.status())) {
                        SecurityContextHolder.clearContext();
                        securityErrorResponder.write(response, ErrorCode.SUSPENDED_ACCOUNT);
                        return;
                    }
                    if (current == null || !Member.STATUS_ACTIVE.equals(current.status())) {
                        // 없는 회원 · 탈퇴 회원의 토큰은 더 이상 유효하지 않은 토큰으로 본다.
                        SecurityContextHolder.clearContext();
                        request.setAttribute(JWT_ERROR_ATTRIBUTE, true);
                    } else {
                        SecurityContextHolder.getContext()
                                .setAuthentication(withCurrentRole(principal.memberId(), current.role(), token));
                    }
                }
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
                request.setAttribute(JWT_ERROR_ATTRIBUTE, true);
            }
        }
        chain.doFilter(request, response);
    }

    /** DB 의 역할로 인증 정보를 만든다. @LoginMember · LoginMemberPrincipal 의 role 도 DB 값과 같아진다. */
    private Authentication withCurrentRole(Long memberId, String role, String token) {
        return new UsernamePasswordAuthenticationToken(
                new LoginMemberPrincipal(memberId, role), token, List.of(new SimpleGrantedAuthority(role)));
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
