package com.ssafy.resolve.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.resolve.domain.member.dto.Member;
import com.ssafy.resolve.domain.member.dto.MemberAuthStatus;
import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 권한은 토큰의 role 이 아니라 DB 의 role 로 만든다. (관리자 권한 회수 · 탈퇴가 기존 토큰에도 바로 반영)
 * 없는 회원 · 탈퇴 회원의 토큰은 인증하지 않은 요청으로 처리한다. DB 없이 모킹한다.
 */
class JwtAuthenticationFilterRoleTest {

    private MemberMapper memberMapper;
    private JwtTokenProvider jwtTokenProvider;
    private JwtAuthenticationFilter filter;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        filter = new JwtAuthenticationFilter(jwtTokenProvider, memberMapper,
                new SecurityErrorResponder(new ObjectMapper()));
        request = new MockHttpServletRequest("GET", "/api/admin/boards");
        request.addHeader("Authorization", "Bearer token");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void tokenWithRole(String role) {
        when(jwtTokenProvider.getAuthentication("token")).thenReturn(new UsernamePasswordAuthenticationToken(
                new LoginMemberPrincipal(1L, role), "token", List.of(new SimpleGrantedAuthority(role))));
    }

    private Authentication runFilter() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        assertThat(chain.getRequest()).isNotNull();
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private static List<String> authorities(Authentication authentication) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }

    @Test
    void 토큰은_관리자여도_DB_가_ROLE_USER_면_ROLE_USER_권한이다() throws Exception {
        tokenWithRole(Member.ROLE_ADMIN);
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_ACTIVE, Member.ROLE_USER));

        Authentication authentication = runFilter();

        assertThat(authorities(authentication)).containsExactly(Member.ROLE_USER);
        assertThat(authentication.getPrincipal()).isEqualTo(new LoginMemberPrincipal(1L, Member.ROLE_USER));
    }

    @Test
    void 토큰은_일반_회원이어도_DB_가_ROLE_ADMIN_이면_ROLE_ADMIN_권한이다() throws Exception {
        tokenWithRole(Member.ROLE_USER);
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_ACTIVE, Member.ROLE_ADMIN));

        Authentication authentication = runFilter();

        assertThat(authorities(authentication)).containsExactly(Member.ROLE_ADMIN);
        assertThat(authentication.getPrincipal()).isEqualTo(new LoginMemberPrincipal(1L, Member.ROLE_ADMIN));
    }

    @Test
    void 탈퇴한_회원의_토큰은_인증_정보를_넣지_않는다() throws Exception {
        tokenWithRole(Member.ROLE_ADMIN);
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_INACTIVE, Member.ROLE_ADMIN));

        assertThat(runFilter()).isNull();
        // 보호된 API 라면 EntryPoint 가 INVALID_TOKEN(401) 으로 응답하도록 표시한다.
        assertThat(request.getAttribute(JwtAuthenticationFilter.JWT_ERROR_ATTRIBUTE)).isEqualTo(true);
    }

    @Test
    void 없는_회원의_토큰은_인증_정보를_넣지_않는다() throws Exception {
        tokenWithRole(Member.ROLE_USER);
        when(memberMapper.findAuthStatusById(1L)).thenReturn(null);

        assertThat(runFilter()).isNull();
    }

    @Test
    void 회원_상태_쿼리는_요청당_한_번만_실행한다() throws Exception {
        tokenWithRole(Member.ROLE_USER);
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_ACTIVE, Member.ROLE_USER));

        runFilter();

        verify(memberMapper, times(1)).findAuthStatusById(any());
    }
}
