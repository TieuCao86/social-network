package com.socialnetwork.module.auth.internal.repository;

import com.socialnetwork.module.auth.internal.entity.EmailVerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface EmailVerificationCodeRepository extends JpaRepository<EmailVerificationCode, UUID> {

    Optional<EmailVerificationCode> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<EmailVerificationCode> findFirstByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(UUID userId);

    long countByUserIdAndCreatedAtAfter(UUID userId, Instant since);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailVerificationCode c set c.consumedAt = :now where c.userId = :userId and c.consumedAt is null")
    int invalidateActive(@Param("userId") UUID userId, @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailVerificationCode c set c.attempts = c.attempts + 1 where c.id = :id")
    int incrementAttempts(@Param("id") UUID id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailVerificationCode c set c.consumedAt = :now where c.id = :id and c.consumedAt is null")
    int consumeIfActive(@Param("id") UUID id, @Param("now") Instant now);

    @Modifying
    @Query("delete from EmailVerificationCode c where c.userId = :userId")
    int deleteAllByUser(@Param("userId") UUID userId);
}
