package com.socialnetwork.module.auth.internal.repository;

import com.socialnetwork.module.auth.internal.entity.PasswordResetOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, UUID> {

    Optional<PasswordResetOtp> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<PasswordResetOtp> findFirstByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(UUID userId);

    long countByUserIdAndCreatedAtAfter(UUID userId, Instant since);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update PasswordResetOtp o set o.consumedAt = :now where o.userId = :userId and o.consumedAt is null")
    int invalidateActive(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update PasswordResetOtp o set o.attempts = o.attempts + 1 where o.id = :id")
    int incrementAttempts(@Param("id") UUID id);

    // Trả về 1 nếu dùng được, 0 nếu đã bị request khác dùng trước (chống dùng OTP hai lần)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update PasswordResetOtp o set o.consumedAt = :now where o.id = :id and o.consumedAt is null")
    int consumeIfActive(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("delete from PasswordResetOtp o where o.userId = :userId")
    int deleteAllByUser(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from PasswordResetOtp o where o.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
