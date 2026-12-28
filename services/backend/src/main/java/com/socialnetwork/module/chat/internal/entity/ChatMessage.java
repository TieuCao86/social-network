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

import java.util.UUID;

@Entity
@Table(schema = "chat", name = "messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class ChatMessage extends BaseEntity {

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    @Column(name = "sender_id", nullable = false)
    private UUID senderId;

    /** null nếu chỉ gửi ảnh, hoặc tin đã thu hồi */
    @Column(length = 2000)
    private String content;

    /** Ảnh đính kèm */
    @Column(name = "file_id")
    private UUID fileId;

    /** Người gửi đã thu hồi tin (nội dung và ảnh bị ẩn với cả hai bên) */
    @Column(name = "recalled_at")
    private java.time.Instant recalledAt;
}
