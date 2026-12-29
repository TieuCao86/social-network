package com.socialnetwork.module.notification.internal.repository;

import com.socialnetwork.module.notification.internal.entity.Notification;
import com.socialnetwork.module.notification.internal.entity.NotificationType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query("""
            SELECT n FROM Notification n
            WHERE n.recipientId = :me
              AND (n.createdAt < :cTime OR (n.createdAt = :cTime AND n.id < :cId))
            ORDER BY n.createdAt DESC, n.id DESC
            """)
    List<Notification> findPage(
            @Param("me") UUID me,
            @Param("cTime") Instant cTime,
            @Param("cId") UUID cId,
            Pageable limit
    );

    /** Nhóm chưa đọc mới nhất (để gom) */
    Optional<Notification> findFirstByRecipientIdAndTypeAndReferenceIdAndReadFalseOrderByCreatedAtDesc(
            UUID recipientId, NotificationType type, UUID referenceId);

    /**
     * Xoá cả nhóm chưa đọc bằng 1 câu DELETE (không qua entity): nhiều event cùng lúc gom vào
     * một nhóm thì không ném StaleObjectStateException, và dòng trùng (nếu có) cũng được xoá luôn.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM Notification n
             WHERE n.recipientId = :recipientId AND n.type = :type
               AND n.referenceId = :referenceId AND n.read = false
            """)
    int deleteUnreadGroup(@Param("recipientId") UUID recipientId,
                          @Param("type") NotificationType type,
                          @Param("referenceId") UUID referenceId);

    long countByRecipientIdAndReadFalse(UUID recipientId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Notification n SET n.read = true WHERE n.id = :id AND n.recipientId = :me")
    int markRead(@Param("id") UUID id, @Param("me") UUID me);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Notification n SET n.read = true WHERE n.recipientId = :me AND n.read = false")
    int markAllAsRead(@Param("me") UUID me);

    /** Chặn nhau: xoá thông báo qua lại giữa 2 người */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM Notification n
            WHERE (n.recipientId = :a AND n.actorId = :b)
               OR (n.recipientId = :b AND n.actorId = :a)
            """)
    int deleteBetween(@Param("a") UUID a, @Param("b") UUID b);

    /** Xoá thông báo user nhận hoặc do user gây ra (dùng khi xoá user). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.recipientId = :userId OR n.actorId = :userId")
    int deleteAllInvolving(@Param("userId") UUID userId);
}