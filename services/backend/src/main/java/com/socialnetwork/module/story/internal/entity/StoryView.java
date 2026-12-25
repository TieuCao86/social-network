package com.socialnetwork.module.story.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "story", name = "story_views")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StoryView {

    @EmbeddedId
    private Id id;

    @Column(name = "viewed_at", nullable = false)
    private Instant viewedAt;

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Id implements Serializable {
        @Column(name = "story_id", nullable = false)
        private UUID storyId;

        @Column(name = "viewer_id", nullable = false)
        private UUID viewerId;
    }
}
