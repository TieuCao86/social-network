package com.socialnetwork.module.post.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(schema = "content", name = "post_reaction_counts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PostReactionCount {

    @EmbeddedId
    private PostReactionCountId id;

    @Column(name = "reaction_count", nullable = false)
    private long reactionCount;
}