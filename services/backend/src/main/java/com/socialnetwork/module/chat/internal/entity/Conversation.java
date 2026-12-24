package com.socialnetwork.module.chat.internal.entity;

import com.socialnetwork.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

/**
 * Cuộc trò chuyện 1-1. Mỗi cặp người dùng chỉ có 1 dòng: userA luôn là id "nhỏ hơn"
 * (theo {@link UUID#compareTo}), để tra cứu cặp (A, B) và (B, A) ra cùng một dòng.
 * Tin nhắn cuối được lưu sẵn ở đây để danh sách hội thoại chỉ cần 1 query.
 */
@Entity
@Table(schema = "chat", name = "conversations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Conversation extends BaseEntity {

    @Column(name = "user_a", nullable = false)
    private UUID userA;

    @Column(name = "user_b", nullable = false)
    private UUID userB;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "last_message_preview", length = 200)
    private String lastMessagePreview;

    @Column(name = "last_sender_id")
    private UUID lastSenderId;

    /** Lần cuối userA mở cuộc trò chuyện (dùng cho "đã xem" và đếm chưa đọc) */
    @Column(name = "user_a_read_at")
    private Instant userAReadAt;

    @Column(name = "user_b_read_at")
    private Instant userBReadAt;

    /** Sắp xếp cặp id để (A, B) và (B, A) luôn ra cùng một thứ tự */
    public static UUID[] orderedPair(UUID x, UUID y) {
        return x.compareTo(y) <= 0 ? new UUID[]{x, y} : new UUID[]{y, x};
    }

    public boolean hasMember(UUID userId) {
        return userA.equals(userId) || userB.equals(userId);
    }

    public UUID otherOf(UUID userId) {
        return userA.equals(userId) ? userB : userA;
    }

    public Instant readAtOf(UUID userId) {
        return userA.equals(userId) ? userAReadAt : userBReadAt;
    }

    public void markReadBy(UUID userId, Instant at) {
        if (userA.equals(userId)) {
            userAReadAt = at;
        } else {
            userBReadAt = at;
        }
    }
}
