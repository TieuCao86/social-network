package com.socialnetwork.module.post.internal.repository;

import java.util.Collection;

import com.socialnetwork.module.post.internal.entity.PostReactionCount;
import com.socialnetwork.module.post.internal.entity.PostReactionCountId;
import com.socialnetwork.module.post.api.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PostReactionCountRepository
        extends JpaRepository<PostReactionCount, PostReactionCountId> {

    @Query("SELECT c FROM PostReactionCount c WHERE c.id.postId = :postId")
    List<PostReactionCount> findByPostId(@Param("postId") UUID postId);

    /**
     * Tăng nguyên tử; tạo dòng mới nếu chưa có (UPSERT, chỉ PostgreSQL).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO content.post_reaction_counts (post_id, type, reaction_count)
            VALUES (:postId, :type, 1)
            ON CONFLICT (post_id, type)
            DO UPDATE SET reaction_count = post_reaction_counts.reaction_count + 1
            """, nativeQuery = true)
    int increment(@Param("postId") UUID postId, @Param("type") String type);

    /**
     * Giảm nguyên tử, không bao giờ xuống dưới 0.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PostReactionCount c
               SET c.reactionCount = c.reactionCount - 1
             WHERE c.id.postId = :postId
               AND c.id.type = :type
               AND c.reactionCount > 0
            """)
    int decrement(@Param("postId") UUID postId, @Param("type") ReactionType type);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PostReactionCount c WHERE c.id.postId IN :postIds")
    int deleteAllByPostIdIn(@Param("postIds") Collection<UUID> postIds);

    @Query("SELECT c FROM PostReactionCount c WHERE c.id.postId IN :postIds AND c.reactionCount > 0")
    List<PostReactionCount> findPositiveByPostIdIn(@Param("postIds") Collection<UUID> postIds);
}
