package com.socialnetwork.common.security;

import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private static final String CLAIM_USERNAME = "username";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_STATUS = "status";

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-ms:86400000}")
    private long jwtExpirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(
                jwtSecret.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String generateToken(
            UUID userId,
            String username,
            UserRole role,
            UserStatus status
    ) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_STATUS, status.name())
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Parse và xác thực token một lần, trả về toàn bộ thông tin cần thiết.
     * Ném JwtException nếu token sai chữ ký, hết hạn, hoặc thiếu/sai claim
     * (ví dụ token cũ được cấp trước khi có claim role/status).
     */
    public JwtPayload parseToken(String token) {
        Claims claims = parseClaims(token);

        String role = claims.get(CLAIM_ROLE, String.class);
        String status = claims.get(CLAIM_STATUS, String.class);

        if (role == null || status == null) {
            throw new JwtException("Token thiếu claim role/status");
        }

        try {
            return new JwtPayload(
                    UUID.fromString(claims.getSubject()),
                    claims.get(CLAIM_USERNAME, String.class),
                    UserRole.valueOf(role),
                    UserStatus.valueOf(status)
            );
        } catch (IllegalArgumentException ex) {
            throw new JwtException("Claim trong token không hợp lệ", ex);
        }
    }

    public UUID getUserIdFromToken(String token) {
        Claims claims = parseClaims(token);
        return UUID.fromString(claims.getSubject());
    }

    public String getUsernameFromToken(String token) {
        Claims claims = parseClaims(token);
        return claims.get(CLAIM_USERNAME, String.class);
    }

    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    @PostConstruct
    void validateSecret() {
        if (jwtSecret == null
                || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret (biến môi trường JWT_SECRET) phải dài ít nhất 32 byte"
                            + " (256 bit) cho thuật toán HS256");
        }
    }

    public Duration getAccessTokenTtl() {
        return Duration.ofMillis(jwtExpirationMs);
    }
}
