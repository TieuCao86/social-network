package com.socialnetwork.module.chat.internal.repository;

import com.socialnetwork.module.chat.internal.entity.Conversation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByUserAAndUserB(UUID userA, UUID userB);

    /** Hội thoại đã có tin nhắn, mới nhất trước, phân trang theo (last_message_at, id) */
    @Query("""
            SELECT c FROM Conversation c
            WHERE (c.userA = :me OR c.userB = :me)
              AND c.lastMessageAt IS NOT NULL
              AND (c.lastMessageAt < :beforeAt OR (c.lastMessageAt = :beforeAt AND c.id < :beforeId))
            ORDER BY c.lastMessageAt DESC, c.id DESC
            """)
    List<Conversation> findPage(@Param("me") UUID me,
                                @Param("beforeAt") Instant beforeAt,
                                @Param("beforeId") UUID beforeId,
                                Pageable pageable);

    /** Số hội thoại có tin chưa đọc (badge trên nút Tin nhắn) */
    @Query("""
            SELECT COUNT(c) FROM Conversation c
            WHERE c.lastMessageAt IS NOT NULL
              AND c.lastSenderId <> :me
              AND ((c.userA = :me AND (c.userAReadAt IS NULL OR c.userAReadAt < c.lastMessageAt))
                OR (c.userB = :me AND (c.userBReadAt IS NULL OR c.userBReadAt < c.lastMessageAt)))
            """)
    long countUnread(@Param("me") UUID me);
}
