package com.ssafy.resolve.domain.auth.google;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.Jwks;
import java.security.Key;
import java.security.PublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import com.ssafy.resolve.global.config.ExternalHttp;

/**
 * Google 공개키(JWKS)로 ID 토큰의 서명을 직접 검증한다. (이미 쓰고 있는 jjwt 를 사용 — 별도 Google 라이브러리 없음)
 * 확인하는 것: 서명, 발급자(iss = Google), 대상(aud = 우리 클라이언트 ID), 만료(exp)
 * 공개키는 메모리에 보관하고, 모르는 키 ID(kid)가 오면 다시 받아온다. (Google 은 키를 주기적으로 교체한다)
 */
@Slf4j
@Component
public class JwksGoogleTokenVerifier implements GoogleTokenVerifier {

    static final String JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";

    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final long CLOCK_SKEW_SECONDS = 60;
    /** 잘못된 kid 를 가진 토큰을 반복해서 보내도 Google 로 요청이 계속 나가지 않게 하는 최소 간격 */
    private static final Duration MIN_REFRESH_INTERVAL = Duration.ofMinutes(1);

    private final String clientId;
    private final Supplier<String> jwksFetcher;

    private volatile Map<String, PublicKey> keys = Map.of();
    private volatile Instant lastFetchedAt = Instant.EPOCH;

    @Autowired
    public JwksGoogleTokenVerifier(GoogleProperties properties) {
        this(properties.clientId(), jwksFetcher(RestClient.builder()
                .requestFactory(ExternalHttp.requestFactory(Duration.ofSeconds(3), Duration.ofSeconds(5)))
                .build()));
    }

    private static Supplier<String> jwksFetcher(RestClient restClient) {
        return () -> restClient.get().uri(JWKS_URL).retrieve().body(String.class);
    }

    /** 테스트에서 공개키 목록을 직접 주입하기 위한 생성자 */
    JwksGoogleTokenVerifier(String clientId, Supplier<String> jwksFetcher) {
        this.clientId = clientId;
        this.jwksFetcher = jwksFetcher;
    }

    @Override
    public GoogleProfile verify(String idToken) {
        if (!StringUtils.hasText(clientId)) {
            throw new BusinessException(ErrorCode.GOOGLE_LOGIN_NOT_CONFIGURED);
        }
        Claims claims;
        try {
            claims = Jwts.parser()
                    .keyLocator(new GoogleKeyLocator())
                    .requireAudience(clientId)
                    .clockSkewSeconds(CLOCK_SKEW_SECONDS)
                    .build()
                    .parseSignedClaims(idToken)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN);
        }
        String email = claims.get("email", String.class);
        if (!ISSUERS.contains(claims.getIssuer()) || !StringUtils.hasText(claims.getSubject())
                || !StringUtils.hasText(email)) {
            throw new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN);
        }
        return new GoogleProfile(
                claims.getSubject(),
                email,
                Boolean.TRUE.equals(claims.get("email_verified", Boolean.class)),
                claims.get("name", String.class));
    }

    /** 토큰 헤더의 kid 에 해당하는 Google 공개키를 찾는다. */
    private final class GoogleKeyLocator extends LocatorAdapter<Key> {
        @Override
        protected Key locate(JwsHeader header) {
            String keyId = header.getKeyId();
            if (keyId == null) {
                throw new JwtException("Google ID 토큰에 kid 가 없습니다.");
            }
            PublicKey key = keys.get(keyId);
            if (key == null && canRefresh()) {
                refreshKeys();
                key = keys.get(keyId);
            }
            if (key == null) {
                throw new JwtException("알 수 없는 Google 서명 키입니다.");
            }
            return key;
        }
    }

    private boolean canRefresh() {
        return keys.isEmpty() || Duration.between(lastFetchedAt, Instant.now()).compareTo(MIN_REFRESH_INTERVAL) >= 0;
    }

    private synchronized void refreshKeys() {
        try {
            Map<String, PublicKey> fetched = new HashMap<>();
            for (Jwk<?> jwk : Jwks.setParser().build().parse(jwksFetcher.get()).getKeys()) {
                if (jwk.getId() != null && jwk.toKey() instanceof PublicKey publicKey) {
                    fetched.put(jwk.getId(), publicKey);
                }
            }
            keys = Map.copyOf(fetched);
            lastFetchedAt = Instant.now();
        } catch (RuntimeException e) {
            log.warn("Google 공개키(JWKS)를 받아오지 못했습니다: {}", e.toString());
            throw new BusinessException(ErrorCode.GOOGLE_LOGIN_UNAVAILABLE);
        }
    }
}
