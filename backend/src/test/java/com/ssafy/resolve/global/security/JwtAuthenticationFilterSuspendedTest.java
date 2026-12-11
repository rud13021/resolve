package com.ssafy.resolve.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** 정지 전에 받은 토큰도 바로 막는다: 유효한 토큰이어도 회원이 SUSPENDED 면 403 + SUSPENDED_ACCOUNT. */
class JwtAuthenticationFilterSuspendedTest {

    private MemberMapper memberMapper;
    private JwtAuthenticationFilter filter;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        memberMapper = mock(MemberMapper.class);
        JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
        when(jwtTokenProvider.getAuthentication("token")).thenReturn(new UsernamePasswordAuthenticationToken(
                new LoginMemberPrincipal(1L, Member.ROLE_USER), "token",
                List.of(new SimpleGrantedAuthority(Member.ROLE_USER))));
        filter = new JwtAuthenticationFilter(jwtTokenProvider, memberMapper,
                new SecurityErrorResponder(new ObjectMapper()));
        request = new MockHttpServletRequest("GET", "/api/members/me");
        request.addHeader("Authorization", "Bearer token");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 정지된_회원의_토큰이면_403_과_SUSPENDED_ACCOUNT_로_응답하고_요청을_넘기지_않는다() throws Exception {
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_SUSPENDED, Member.ROLE_USER));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"SUSPENDED_ACCOUNT\"")
                .contains("이용이 정지된 계정입니다.")
                .doesNotContain("reason");
        assertThat(chain.getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void 활성_회원은_인증_정보를_넣고_넘긴다() throws Exception {
        when(memberMapper.findAuthStatusById(1L))
                .thenReturn(new MemberAuthStatus(Member.STATUS_ACTIVE, Member.ROLE_USER));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }
}
