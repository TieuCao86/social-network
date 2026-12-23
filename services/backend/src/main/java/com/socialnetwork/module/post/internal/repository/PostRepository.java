package com.socialnetwork.module.post.internal.repository;

import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.enums.PostStatus;
import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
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

    @Query("""
    SELECT p FROM Post p
    WHERE p.status = :status
      AND p.authorId NOT IN :blockedIds
      AND (
            p.authorId = :me
         OR (p.authorId IN :friendIds AND p.visibility IN :friendLevels)
         OR (p.authorId IN :followingIds AND p.visibility = :publicLevel)
      )
      AND (p.createdAt < :cTime OR (p.createdAt = :cTime AND p.id < :cId))
    ORDER BY p.createdAt DESC, p.id DESC
    """)
    List<Post> findFeedPage(
            @Param("status") PostStatus status,
            @Param("me") UUID me,
            @Param("friendIds") Collection<UUID> friendIds,
            @Param("friendLevels") Collection<PostVisibility> friendLevels,
            @Param("followingIds") Collection<UUID> followingIds,
            @Param("publicLevel") PostVisibility publicLevel,
            @Param("blockedIds") Collection<UUID> blockedIds,
            @Param("cTime") Instant cTime,
            @Param("cId") UUID cId,
            Pageable limit
    );

    @Query("""
    SELECT p FROM Post p
    WHERE p.authorId = :authorId
      AND p.status = :status
      AND p.visibility IN :levels
      AND (p.createdAt < :cTime OR (p.createdAt = :cTime AND p.id < :cId))
    ORDER BY p.createdAt DESC, p.id DESC
    """)
    List<Post> findUserPostsPage(
            @Param("authorId") UUID authorId,
            @Param("status") PostStatus status,
            @Param("levels") Collection<PostVisibility> levels,
            @Param("cTime") Instant cTime,
            @Param("cId") UUID cId,
            Pageable limit
    );

    /**
     * Bài gợi ý: công khai, ngoài mạng lưới của người xem, trong khoảng [from, to).
     * Xếp theo độ quan tâm (bình luận nặng gấp đôi cảm xúc), rồi mới nhất trước.
     */
    @Query("""
    SELECT p FROM Post p
    WHERE p.status = :status
      AND p.visibility = :publicLevel
      AND p.authorId NOT IN :excludedIds
      AND p.createdAt >= :from
      AND p.createdAt < :to
    ORDER BY (p.reactionCount + 2 * p.commentCount) DESC, p.createdAt DESC, p.id DESC
    """)
    Slice<Post> findDiscoverPage(
            @Param("status") PostStatus status,
            @Param("publicLevel") PostVisibility publicLevel,
            @Param("excludedIds") Collection<UUID> excludedIds,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );
}
