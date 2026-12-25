package com.socialnetwork.module.story.internal.entity;

import com.socialnetwork.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "story", name = "stories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Story extends BaseEntity {

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    /** null với tin chỉ có chữ */
    @Column(name = "file_id")
    private UUID fileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "media_type", length = 10)
    private StoryMediaType mediaType;

    @Column(length = 250)
    private String caption;

    /** Mã nền cho tin chữ, ví dụ "teal", "sunset" (web tự đổi ra màu) */
    @Column(length = 20)
    private String background;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
