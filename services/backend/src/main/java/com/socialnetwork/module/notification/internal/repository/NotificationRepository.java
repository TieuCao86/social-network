package com.socialnetwork.module.notification.internal.repository;

import com.socialnetwork.module.notification.internal.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(
            UUID recipientId,
            Pageable pageable
    );

    long countByRecipientIdAndReadFalse(UUID recipientId);

    boolean existsByIdAndRecipientId(UUID id, UUID recipientId);

    @Modifying
    @Query("""
        UPDATE Notification n
        SET n.read = true
        WHERE n.recipientId = :recipientId
          AND n.read = false
    """)
    int markAllAsRead(@Param("recipientId") UUID recipientId);

    /** Xoá thông báo user nhận hoặc do user gây ra (dùng khi xoá user). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM Notification n
             WHERE n.recipientId = :userId
                OR n.actorId = :userId
            """)
    int deleteAllInvolving(@Param("userId") UUID userId);
}
