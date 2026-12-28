package com.socialnetwork.module.auth.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.auth.internal.entity.EmailVerificationCode;
import com.socialnetwork.module.auth.internal.mail.PasswordResetMailer;
import com.socialnetwork.module.auth.internal.repository.EmailVerificationCodeRepository;
import com.socialnetwork.module.user.api.UserAccountStateApi;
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

/** Mã 6 số xác minh email sau khi đăng ký (giống luồng quên mật khẩu). */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    static final Duration CODE_TTL = Duration.ofMinutes(15);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    static final int MAX_PER_HOUR = 5;
    static final int MAX_ATTEMPTS = 5;

    private final EmailVerificationCodeRepository repository;
    private final UserAccountStateApi accountState;
    private final PasswordResetMailer mailer;

    @Value("${app.otp.secret}")
    private String secret;

    /**
     * Gửi mã mới. quiet=true (gọi lúc đăng ký): bỏ qua im lặng khi bị giới hạn tần suất;
     * quiet=false (người dùng bấm "Gửi lại"): báo lỗi để hiển thị.
     */
    @Transactional
    public void send(UUID userId, boolean quiet) {
        if (!accountState.isEmailVerificationPending(userId)) {
            return; // đã xác minh hoặc đăng ký bằng số điện thoại
        }
        String email = accountState.findEmail(userId).orElse(null);
        if (email == null) {
            return;
        }

        Instant now = Instant.now();
        var last = repository.findFirstByUserIdOrderByCreatedAtDesc(userId);
        if (last.isPresent() && last.get().getCreatedAt() != null
                && last.get().getCreatedAt().isAfter(now.minus(RESEND_COOLDOWN))) {
            if (quiet) return;
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "Vui lòng chờ 1 phút trước khi gửi lại mã.");
        }
        if (repository.countByUserIdAndCreatedAtAfter(userId, now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            if (quiet) return;
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "Bạn đã yêu cầu quá nhiều mã. Thử lại sau 1 giờ.");
        }

        repository.invalidateActive(userId, now);
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        repository.save(EmailVerificationCode.builder()
                .userId(userId)
                .codeHash(hash(userId, code))
                .expiresAt(now.plus(CODE_TTL))
                .build());

        Runnable mail = () -> mailer.sendEmailVerification(email, code, CODE_TTL.toMinutes());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    mail.run();
                }
            });
        } else {
            mail.run();
        }
    }

    // noRollbackFor: nhập sai vẫn phải lưu việc tăng số lần thử
    @Transactional(noRollbackFor = BusinessException.class)
    public void verify(UUID userId, String code) {
        if (!accountState.isEmailVerificationPending(userId)) {
            return; // đã xác minh rồi: coi như thành công
        }
        Instant now = Instant.now();
        EmailVerificationCode record = repository.findFirstByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(userId)
                .orElseThrow(EmailVerificationService::invalid);
        if (record.getExpiresAt().isBefore(now) || record.getAttempts() >= MAX_ATTEMPTS) {
            throw invalid();
        }
        boolean matches = code != null && MessageDigest.isEqual(
                record.getCodeHash().getBytes(StandardCharsets.UTF_8),
                hash(userId, code.trim()).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            repository.incrementAttempts(record.getId());
            throw invalid();
        }
        if (repository.consumeIfActive(record.getId(), now) == 0) {
            throw invalid();
        }
        accountState.markEmailVerified(userId);
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.EMAIL_VERIFICATION_CODE_INVALID);
    }

    private String hash(UUID userId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("verify:" + userId + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
