package com.socialnetwork.module.post.internal.entity;

import com.socialnetwork.common.entity.BaseEntity;
import com.socialnetwork.module.file.api.MediaType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

@Entity
@Table(schema = "content", name = "post_media")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PostMedia extends BaseEntity {

    @Column(name = "post_id", nullable = false)
    private UUID postId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MediaType type;

    @Column(name = "file_id", nullable = false)
    private UUID fileId;

    @Builder.Default
    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    @Builder.Default
    @Column(name = "reaction_count", nullable = false)
    private long reactionCount = 0;
}