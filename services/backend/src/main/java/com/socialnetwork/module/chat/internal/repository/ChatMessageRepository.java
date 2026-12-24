package com.socialnetwork.module.chat.internal.repository;

import com.socialnetwork.module.chat.internal.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    /** Tin nhắn mới nhất trước, phân trang lùi về quá khứ theo (created_at, id) */
    @Query("""
            SELECT m FROM ChatMessage m
            WHERE m.conversationId = :conversationId
              AND (m.createdAt < :beforeAt OR (m.createdAt = :beforeAt AND m.id < :beforeId))
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    List<ChatMessage> findPage(@Param("conversationId") UUID conversationId,
                               @Param("beforeAt") Instant beforeAt,
                               @Param("beforeId") UUID beforeId,
                               Pageable pageable);

    /**
     * Đếm tin chưa đọc của nhiều hội thoại cùng lúc (1 query cho cả trang danh sách).
     * Kết quả: [conversationId, count]
     */
    @Query("""
            SELECT m.conversationId, COUNT(m) FROM ChatMessage m, Conversation c
            WHERE c.id = m.conversationId
              AND c.id IN :ids
              AND m.senderId <> :me
              AND m.createdAt > COALESCE(CASE WHEN c.userA = :me THEN c.userAReadAt ELSE c.userBReadAt END, :epoch)
            GROUP BY m.conversationId
            """)
    List<Object[]> countUnreadByConversation(@Param("ids") Collection<UUID> ids,
                                             @Param("me") UUID me,
                                             @Param("epoch") Instant epoch);
}
