package com.socialnetwork.module.post.internal.repository;

import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostRepository extends JpaRepository<Post, UUID> {

    boolean existsByIdAndStatus(
            UUID id,
            PostStatus status
    );

    Page<Post> findByAuthorIdAndStatusOrderByCreatedAtDesc(
            UUID authorId,
            PostStatus status,
            Pageable pageable
    );

    /**
     * Bài viết của một tác giả, chỉ gồm các mức visibility được phép xem.
     */
    Page<Post> findByAuthorIdAndStatusAndVisibilityInOrderByCreatedAtDesc(
            UUID authorId,
            PostStatus status,
            Collection<PostVisibility> visibilities,
            Pageable pageable
    );

    Page<Post> findByStatusAndVisibilityOrderByCreatedAtDesc(
            PostStatus status,
            PostVisibility visibility,
            Pageable pageable
    );

    Page<Post> findByAuthorIdInAndStatusOrderByCreatedAtDesc(
            List<UUID> authorIds,
            PostStatus status,
            Pageable pageable
    );

    @Query("""
    SELECT p
    FROM Post p
    WHERE p.authorId IN :authorIds
      AND p.status = :status
      AND (
          p.authorId = :currentUserId
          OR p.visibility <> :privateVisibility
      )
    ORDER BY p.createdAt DESC
    """)
    Page<Post> findFeedPosts(
            @Param("authorIds") List<UUID> authorIds,
            @Param("currentUserId") UUID currentUserId,
            @Param("status") PostStatus status,
            @Param("privateVisibility") PostVisibility privateVisibility,
            Pageable pageable
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Post p
               SET p.commentCount = p.commentCount + 1
             WHERE p.id = :postId
               AND p.status = :status
            """)
    int incrementCommentCount(
            @Param("postId") UUID postId,
            @Param("status") PostStatus status
    );

    /** Giảm bộ đếm nguyên tử, không bao giờ xuống dưới 0. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Post p
               SET p.commentCount = p.commentCount - 1
             WHERE p.id = :postId
               AND p.commentCount > 0
            """)
    int decrementCommentCount(@Param("postId") UUID postId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Post p SET p.reactionCount = p.reactionCount + 1 WHERE p.id = :postId")
    int incrementReactionCount(@Param("postId") UUID postId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Post p
               SET p.reactionCount = p.reactionCount - 1
             WHERE p.id = :postId
               AND p.reactionCount > 0
            """)
    int decrementReactionCount(@Param("postId") UUID postId);

    @Query("SELECT p.id FROM Post p WHERE p.authorId = :authorId")
    List<UUID> findIdsByAuthorId(@Param("authorId") UUID authorId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Post p WHERE p.id IN :ids")
    int deleteAllByIdIn(@Param("ids") Collection<UUID> ids);

    /** Trừ bộ đếm comment một lượng cùng lúc, không xuống dưới 0. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Post p
               SET p.commentCount = CASE
                       WHEN p.commentCount > :amount THEN p.commentCount - :amount
                       ELSE 0
                   END
             WHERE p.id = :postId
            """)
    int decreaseCommentCount(@Param("postId") UUID postId, @Param("amount") long amount);

    long countByAuthorIdAndStatusAndVisibilityIn(
            UUID authorId,
            PostStatus status,
            Collection<PostVisibility> visibilities
    );
}
