package com.ssafy.resolve.domain.auth.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.resolve.global.exception.BusinessException;
import com.ssafy.resolve.global.exception.ErrorCode;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Google ID 토큰 검증. 실제 Google 서버 대신 테스트에서 만든 RSA 키로 서명한 토큰과 그 공개키(JWKS)를 쓴다.
 */
class JwksGoogleTokenVerifierTest {

    private static final String CLIENT_ID = "test-client-id.apps.googleusercontent.com";
    private static final String KEY_ID = "test-key-1";

    private static KeyPair googleKey;
    private static KeyPair otherKey;
    private static String jwks;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        googleKey = generator.generateKeyPair();
        otherKey = generator.generateKeyPair();
        jwks = jwksOf(KEY_ID, (RSAPublicKey) googleKey.getPublic());
    }

    private static String jwksOf(String keyId, RSAPublicKey key) {
        return "{\"keys\":[{\"kty\":\"RSA\",\"alg\":\"RS256\",\"use\":\"sig\",\"kid\":\"" + keyId + "\","
                + "\"n\":\"" + base64Url(key.getModulus()) + "\",\"e\":\"" + base64Url(key.getPublicExponent()) + "\"}]}";
    }

    /** JWK 는 부호 없는 big-endian 값을 쓴다. (BigInteger 가 붙이는 부호용 0 바이트 제거) */
    private static String base64Url(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = java.util.Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static JwtBuilder token() {
        return Jwts.builder()
                .header().keyId(KEY_ID).and()
                .issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and()
                .subject("google-sub-123")
                .claim("email", "user@gmail.com")
                .claim("email_verified", true)
                .claim("name", "홍길동")
                .expiration(new Date(System.currentTimeMillis() + 3_600_000));
    }

    private static String signed(JwtBuilder builder) {
        return builder.signWith(googleKey.getPrivate(), Jwts.SIG.RS256).compact();
    }

    private static JwksGoogleTokenVerifier verifier() {
        return new JwksGoogleTokenVerifier(CLIENT_ID, () -> jwks);
    }

    private static void assertRejected(JwksGoogleTokenVerifier verifier, String idToken, ErrorCode expected) {
        assertThatThrownBy(() -> verifier.verify(idToken))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 올바른_토큰이면_계정_정보를_돌려준다() {
        GoogleProfile profile = verifier().verify(signed(token()));

        assertThat(profile).isEqualTo(new GoogleProfile("google-sub-123", "user@gmail.com", true, "홍길동"));
    }

    @Test
    void 발급자가_accounts_google_com_형태여도_허용한다() {
        assertThat(verifier().verify(signed(token().issuer("accounts.google.com"))).email())
                .isEqualTo("user@gmail.com");
    }

    @Test
    void email_verified_가_없으면_false_로_본다() {
        assertThat(verifier().verify(signed(token().claim("email_verified", null))).emailVerified()).isFalse();
    }

    @Test
    void 다른_앱용으로_발급된_토큰은_거절한다() {
        String idToken = Jwts.builder()
                .header().keyId(KEY_ID).and()
                .issuer("https://accounts.google.com")
                .audience().add("another-app.apps.googleusercontent.com").and()
                .subject("google-sub-123")
                .claim("email", "user@gmail.com")
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(googleKey.getPrivate(), Jwts.SIG.RS256)
                .compact();

        assertRejected(verifier(), idToken, ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void Google_이_발급하지_않은_토큰은_거절한다() {
        assertRejected(verifier(), signed(token().issuer("https://evil.example.com")), ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void 만료된_토큰은_거절한다() {
        String idToken = signed(token().expiration(new Date(System.currentTimeMillis() - 600_000)));

        assertRejected(verifier(), idToken, ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void 다른_키로_서명한_토큰은_거절한다() {
        String idToken = token().signWith(otherKey.getPrivate(), Jwts.SIG.RS256).compact();

        assertRejected(verifier(), idToken, ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void 서명이_없는_토큰과_형식이_틀린_값은_거절한다() {
        assertRejected(verifier(), token().compact(), ErrorCode.INVALID_GOOGLE_TOKEN);
        assertRejected(verifier(), "not-a-jwt", ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void 이메일이_없는_토큰은_거절한다() {
        assertRejected(verifier(), signed(token().claim("email", null)), ErrorCode.INVALID_GOOGLE_TOKEN);
    }

    @Test
    void 모르는_키_ID_면_거절하고_공개키를_연달아_다시_받아오지_않는다() {
        AtomicInteger fetchCount = new AtomicInteger();
        JwksGoogleTokenVerifier verifier = new JwksGoogleTokenVerifier(CLIENT_ID, () -> {
            fetchCount.incrementAndGet();
            return jwks;
        });
        String unknownKeyToken = Jwts.builder()
                .header().keyId("unknown-key").and()
                .issuer("https://accounts.google.com")
                .audience().add(CLIENT_ID).and()
                .subject("google-sub-123")
                .claim("email", "user@gmail.com")
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(otherKey.getPrivate(), Jwts.SIG.RS256)
                .compact();

        assertRejected(verifier, unknownKeyToken, ErrorCode.INVALID_GOOGLE_TOKEN);
        assertRejected(verifier, unknownKeyToken, ErrorCode.INVALID_GOOGLE_TOKEN);
        assertThat(verifier.verify(signed(token())).subject()).isEqualTo("google-sub-123");

        assertThat(fetchCount).hasValue(1);
    }

    @Test
    void 클라이언트_ID_가_설정되지_않았으면_503() {
        assertRejected(new JwksGoogleTokenVerifier("", () -> jwks), signed(token()),
                ErrorCode.GOOGLE_LOGIN_NOT_CONFIGURED);
        assertRejected(new JwksGoogleTokenVerifier(null, () -> jwks), signed(token()),
                ErrorCode.GOOGLE_LOGIN_NOT_CONFIGURED);
    }

    @Test
    void Google_공개키를_받아오지_못하면_502() {
        JwksGoogleTokenVerifier verifier = new JwksGoogleTokenVerifier(CLIENT_ID, () -> {
            throw new IllegalStateException("network down");
        });

        assertRejected(verifier, signed(token()), ErrorCode.GOOGLE_LOGIN_UNAVAILABLE);
    }
}
