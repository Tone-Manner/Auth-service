package com.textrefiner.authservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** 토큰 종류(access/refresh) 구분 테스트. DB/Eureka 없이 실행된다. */
class JwtProviderTokenTypeTest {

    // 하이픈이 없는 영숫자 32자(길이가 4의 배수라 Base64로 해석될 수 있는 형태)
    private static final String SECRET = "abcdefghijklmnopqrstuvwxyz012345";

    private final JwtProvider provider = new JwtProvider(SECRET, 3_600_000L);

    @Test
    @DisplayName("access 토큰은 access 검증만 통과한다")
    void accessTokenPassesOnlyAccessValidation() {
        String token = provider.createAccessToken("user@example.com", "ROLE_USER");

        assertThat(provider.validateAccessToken(token)).isTrue();
        assertThat(provider.validateRefreshToken(token)).isFalse();
    }

    @Test
    @DisplayName("refresh 토큰은 일반 API용 access 검증을 통과하지 못한다")
    void refreshTokenIsRejectedAsAccessToken() {
        String token = provider.createRefreshToken("user@example.com");

        assertThat(provider.validateRefreshToken(token)).isTrue();
        assertThat(provider.validateAccessToken(token)).isFalse();
    }

    @Test
    @DisplayName("시크릿이 Base64로 해석 가능한 형태여도 gateway처럼 UTF-8 바이트 키로 검증된다")
    void tokenIsVerifiableWithUtf8Key() {
        String token = provider.createAccessToken("user@example.com", "ROLE_USER");

        // gateway JwtAuthenticationFilter와 동일한 방식으로 키를 만들어 직접 파싱한다
        SecretKey gatewayStyleKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String subject = Jwts.parserBuilder().setSigningKey(gatewayStyleKey).build()
                .parseClaimsJws(token).getBody().getSubject();

        assertThat(subject).isEqualTo("user@example.com");
    }
}
