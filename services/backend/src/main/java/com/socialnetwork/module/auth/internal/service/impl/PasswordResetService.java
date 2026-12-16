package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.auth.internal.entity.PasswordResetOtp;
import com.socialnetwork.module.auth.internal.mail.PasswordResetMailer;
import com.socialnetwork.module.auth.internal.repository.PasswordResetOtpRepository;
import com.socialnetwork.module.user.api.UserAccountApi;
import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration OTP_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_PER_HOUR = 5;
    private static final int MAX_ATTEMPTS = 5;

    private final PasswordResetOtpRepository otpRepository;
    private final UserQueryApi userQueryApi;
    private final UserAccountApi userAccountApi;
    private final RefreshTokenService refreshTokenService;
    private final PasswordResetMailer mailer;

    @Value("${app.otp.secret}")
    private String otpSecret;

    /** Luôn im lặng nếu email không tồn tại, bị khóa, hoặc bị giới hạn tần suất. */
    @Transactional
    public void requestReset(String rawEmail) {
        String email = normalize(rawEmail);

        UserCredentials user = userQueryApi.findCredentialsByLogin(email).orElse(null);
        if (user == null || user.status() != UserStatus.ACTIVE) {
            return;
        }

        Instant now = Instant.now();

        var last = otpRepository.findFirstByUserIdOrderByCreatedAtDesc(user.userId());
        if (last.isPresent() && last.get().getCreatedAt().isAfter(now.minus(RESEND_COOLDOWN))) {
            return;
        }
        if (otpRepository.countByUserIdAndCreatedAtAfter(user.userId(), now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            return;
        }

        otpRepository.invalidateActive(user.userId(), now);   // mỗi lúc chỉ 1 OTP có hiệu lực

        String otp = "%06d".formatted(RANDOM.nextInt(1_000_000));
        otpRepository.save(PasswordResetOtp.builder()
                .userId(user.userId())
                .otpHash(hash(user.userId(), otp))
                .expiresAt(now.plus(OTP_TTL))
                .build());

        // Chỉ gửi mail SAU KHI transaction commit
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                mailer.sendOtp(email, otp, OTP_TTL.toMinutes());
            }
        });
    }

    // noRollbackFor: lần nhập sai vẫn phải lưu việc tăng attempts dù ném lỗi
    @Transactional(noRollbackFor = BusinessException.class)
    public void reset(String rawEmail, String otp, String newPassword) {
        Instant now = Instant.now();

        UserCredentials user = userQueryApi.findCredentialsByLogin(normalize(rawEmail))
                .orElseThrow(PasswordResetService::invalid);
        if (user.status() != UserStatus.ACTIVE) {
            throw invalid();
        }

        PasswordResetOtp record = otpRepository
                .findFirstByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(user.userId())
                .orElseThrow(PasswordResetService::invalid);

        if (record.getExpiresAt().isBefore(now) || record.getAttempts() >= MAX_ATTEMPTS) {
            throw invalid();
        }

        boolean matches = MessageDigest.isEqual(
                record.getOtpHash().getBytes(StandardCharsets.UTF_8),
                hash(user.userId(), otp).getBytes(StandardCharsets.UTF_8));

        if (!matches) {
            otpRepository.incrementAttempts(record.getId());
            throw invalid();
        }

        if (otpRepository.consumeIfActive(record.getId(), now) == 0) {
            throw invalid();
        }

        userAccountApi.resetPassword(user.userId(), newPassword);
        refreshTokenService.revokeAllForUser(user.userId());   // đá mọi thiết bị ra
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.PASSWORD_RESET_OTP_INVALID);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();   // đăng ký lưu email chữ thường
    }

    private String hash(UUID userId, String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(otpSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal((userId + ":" + otp).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
