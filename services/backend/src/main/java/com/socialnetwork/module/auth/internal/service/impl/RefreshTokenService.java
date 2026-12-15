package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.auth.internal.entity.RefreshToken;
import com.socialnetwork.module.auth.internal.repository.RefreshTokenRepository;
import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record IssuedToken(String raw, Instant expiresAt) {}
    public record Rotation(UserCredentials user, IssuedToken refreshToken) {}

    private final RefreshTokenRepository repository;
    private final UserQueryApi userQueryApi;

    @Value("${app.jwt.refresh-expiration-days-web:7}")
    private long webDays;

    @Value("${app.jwt.refresh-expiration-days-mobile:30}")
    private long mobileDays;

    /** Dùng khi login: mở family mới. */
    @Transactional
    public IssuedToken issueNewFamily(UUID userId, String clientType) {
        return create(userId, UUID.randomUUID(), clientType);
    }

    /** Dùng khi /refresh: xoay vòng. */
    @Transactional(noRollbackFor = BusinessException.class)
    public Rotation rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        Instant now = Instant.now();

        RefreshToken current = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));

        UUID tokenId = current.getId();
        UUID familyId = current.getFamilyId();
        String clientType = current.getClientType();

        // Token đã xoay/thu hồi mà vẫn bị dùng lại → nghi bị đánh cắp → hủy cả family
        if (current.getRevokedAt() != null) {
            repository.revokeFamily(familyId, now);
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_REVOKED);
        }
        if (current.getExpiresAt().isBefore(now)) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
        }

        UserCredentials user = userQueryApi.findCredentialsById(current.getUserId()).orElse(null);
        if (user == null || user.status() != UserStatus.ACTIVE) {
            repository.revokeFamily(familyId, now);
            throw new BusinessException(ErrorCode.USER_NOT_ACTIVE);
        }

        // 2 request song song cùng 1 token: chỉ 1 request thắng
        if (repository.revokeIfActive(tokenId, now) == 0) {
            repository.revokeFamily(familyId, now);
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_REVOKED);
        }

        return new Rotation(user, create(user.userId(), familyId, clientType));
    }

    /** Đăng xuất thiết bị hiện tại: hủy cả family của token. Luôn im lặng nếu token sai. */
    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        repository.findByTokenHash(hash(rawToken))
                .ifPresent(t -> repository.revokeFamily(t.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllByUser(userId, Instant.now());
    }

    private IssuedToken create(UUID userId, UUID familyId, String clientType) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        long days = "MOBILE".equalsIgnoreCase(clientType) ? mobileDays : webDays;
        Instant expiresAt = Instant.now().plus(Duration.ofDays(days));

        repository.save(RefreshToken.builder()
                .userId(userId).familyId(familyId)
                .tokenHash(hash(raw)).clientType(clientType)
                .expiresAt(expiresAt).build());

        return new IssuedToken(raw, expiresAt);   // raw chỉ tồn tại ở đây và trong response
    }

    private static String hash(String raw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
