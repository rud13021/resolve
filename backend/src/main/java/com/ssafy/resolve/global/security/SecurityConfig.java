package com.ssafy.resolve.global.security;

import com.ssafy.resolve.domain.member.mapper.MemberMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Spring Security 설정 — 세션 없이(STATELESS) JWT 로만 인증한다.
 * 인증 없이 호출 가능한 API 는 docs/api_spec.md 의 "인증 X" 항목과 맞춘다.
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] SWAGGER_PATHS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"
    };

    /** 인증 없이 호출 가능한 GET API */
    private static final String[] PUBLIC_GET_PATHS = {
            "/api/auth/check-email", "/api/auth/check-login-id", "/api/auth/check-nickname",
            "/api/problems", "/api/problems/**",
            "/api/concepts/**",
            "/api/challenges", "/api/challenges/*",
            "/api/boards", "/api/boards/*", "/api/boards/*/comments",
            "/api/community/images/*",
            "/api/members/search",
            "/api/members/{memberId:\\d+}", "/api/members/{memberId:\\d+}/follows",
            "/api/payments/plans",
            "/api/site-notice"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final SecurityErrorResponder securityErrorResponder;
    private final MemberMapper memberMapper;

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(SWAGGER_PATHS).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login", "/api/auth/restore",
                                "/api/auth/restore/send-code", "/api/auth/email/send-code", "/api/auth/email/verify-code",
                                "/api/auth/google", "/api/auth/google/signup", "/api/auth/google/restore",
                                "/api/auth/google/restore/send-code", "/api/auth/password-reset/send-code",
                                "/api/auth/password-reset/verify-code", "/api/auth/password-reset").permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityErrorResponder)
                        .accessDeniedHandler(securityErrorResponder))
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider, memberMapper, securityErrorResponder),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** CORS: 프론트(5173)에서 Authorization 헤더를 포함해 호출할 수 있도록 허용 */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
