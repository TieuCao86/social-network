package com.socialnetwork.common.security;

import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long!!";
    private static final long FIFTEEN_MINUTES_MS = 900_000L;

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", FIFTEEN_MINUTES_MS);
    }

    private Claims claimsOf(String token) {
        return Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @Test
    @DisplayName("Access token hết hạn đúng 15 phút sau khi cấp")
    void accessToken_Expires15Minutes() {
        String token = provider.generateToken(UUID.randomUUID(), "user", UserRole.USER, UserStatus.ACTIVE);

        Claims claims = claimsOf(token);
        long lifetimeMs = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();

        assertEquals(FIFTEEN_MINUTES_MS, lifetimeMs);
        assertEquals(Duration.ofMinutes(15), provider.getAccessTokenTtl());
    }

    @Test
    @DisplayName("Access token đã hết hạn - parseToken ném ExpiredJwtException")
    void expiredAccessToken_Rejected() {
        String expired = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("username", "user")
                .claim("role", "USER")
                .claim("status", "ACTIVE")
                .issuedAt(new Date(System.currentTimeMillis() - FIFTEEN_MINUTES_MS - 60_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThrows(ExpiredJwtException.class, () -> provider.parseToken(expired));
        assertFalse(provider.validateToken(expired));
    }

    @Test
    @DisplayName("Token chứa đủ claim userId, username, role, status")
    void token_ContainsClaims() {
        UUID userId = UUID.randomUUID();
        String token = provider.generateToken(userId, "alice", UserRole.ADMIN, UserStatus.ACTIVE);

        JwtPayload payload = provider.parseToken(token);

        assertEquals(userId, payload.userId());
        assertEquals("alice", payload.username());
        assertEquals(UserRole.ADMIN, payload.role());
        assertEquals(UserStatus.ACTIVE, payload.status());
    }

    @Test
    @DisplayName("Secret ngắn hơn 32 byte - không cho khởi động")
    void shortSecret_FailsFast() {
        ReflectionTestUtils.setField(provider, "jwtSecret", "too-short");

        assertThrows(IllegalStateException.class, () -> provider.validateSecret());
    }

    @Test
    @DisplayName("application.yml: access 15 phút, refresh WEB 7 ngày, MOBILE 30 ngày")
    void productionConfig_TokenLifetimes() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties props = yaml.getObject();

        assertNotNull(props);
        assertEquals("900000", props.getProperty("app.jwt.expiration-ms"));
        assertEquals("7", props.getProperty("app.jwt.refresh-expiration-days-web"));
        assertEquals("30", props.getProperty("app.jwt.refresh-expiration-days-mobile"));
    }
}
