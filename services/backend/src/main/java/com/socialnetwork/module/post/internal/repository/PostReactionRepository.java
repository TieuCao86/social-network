package com.socialnetwork.module.post.internal.repository;

import java.util.Collection;

import com.socialnetwork.module.post.internal.entity.PostReaction;
import com.socialnetwork.module.post.api.ReactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostReactionRepository
        extends JpaRepository<PostReaction, UUID> {

    Optional<PostReaction> findByPostIdAndUserId(
            UUID postId,
            UUID userId
    );


    /*
     * ============================================================
     * REACTION SUMMARY - SINGLE POST
     * ============================================================
     */

    interface ReactionCountProjection {

        ReactionType getType();

        Long getCount();
    }

    @Query("""
        SELECT
            r.type AS type,
            COUNT(r) AS count
        FROM PostReaction r
        WHERE r.postId = :postId
        GROUP BY r.type
        """)
    List<ReactionCountProjection> countReactionsByPostIdGroupedByType(
            @Param("postId") UUID postId
    );

    @Query("""
    SELECT r
    FROM PostReaction r
    WHERE r.userId = :userId
      AND r.postId IN :postIds
""")
    List<PostReaction> findByUserIdAndPostIdIn(
            @Param("userId") UUID userId,
            @Param("postIds") List<UUID> postIds
    );


    /*
     * ============================================================
     * REACTION SUMMARY - MULTIPLE POSTS
     * ============================================================
     */

    interface ReactionCountByPostProjection {

        UUID getPostId();

        ReactionType getType();

        Long getCount();
    }

    @Query("""
        SELECT
            r.postId AS postId,
            r.type AS type,
            COUNT(r) AS count
        FROM PostReaction r
        WHERE r.postId IN :postIds
        GROUP BY r.postId, r.type
        """)
    List<ReactionCountByPostProjection> countReactionsByPostIds(
            @Param("postIds") List<UUID> postIds
    );


    /*
     * ============================================================
     * CURRENT USER REACTIONS - MULTIPLE POSTS
     * ============================================================
     */

    @Query("""
        SELECT r
        FROM PostReaction r
        WHERE r.postId IN :postIds
          AND r.userId = :userId
        """)
    List<PostReaction> findByPostIdInAndUserId(
            @Param("postIds") List<UUID> postIds,
            @Param("userId") UUID userId
    );


    /*
     * ============================================================
     * PAGINATION
     * ============================================================
     */

    Page<PostReaction> findByPostIdOrderByCreatedAtDesc(
            UUID postId,
            Pageable pageable
    );

    Page<PostReaction> findByPostIdAndTypeOrderByCreatedAtDesc(
            UUID postId,
            ReactionType type,
            Pageable pageable
    );

    /**
     * Thêm reaction nếu user CHƯA có. Trả về 1 nếu thêm được,
     * 0 nếu đã có (request song song của cùng user vừa thêm trước).
     * id / created_at / updated_at dùng DEFAULT của bảng.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO content.post_reactions (post_id, user_id, type)
            VALUES (:postId, :userId, :type)
            ON CONFLICT (post_id, user_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("postId") UUID postId,
            @Param("userId") UUID userId,
            @Param("type") String type
    );

    /**
     * Xóa reaction nếu đang đúng type. Trả về 0 nếu đã bị xóa/đổi bởi request khác.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM PostReaction r
             WHERE r.postId = :postId
               AND r.userId = :userId
               AND r.type = :type
            """)
    int removeReaction(
            @Param("postId") UUID postId,
            @Param("userId") UUID userId,
            @Param("type") ReactionType type
    );

    /**
     * Đổi type nếu đang đúng oldType. Trả về 0 nếu đã bị request khác thay đổi.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PostReaction r
               SET r.type = :newType
             WHERE r.postId = :postId
               AND r.userId = :userId
               AND r.type = :oldType
            """)
    int changeType(
            @Param("postId") UUID postId,
            @Param("userId") UUID userId,
            @Param("oldType") ReactionType oldType,
            @Param("newType") ReactionType newType
    );

    @Query("SELECT r FROM PostReaction r WHERE r.userId = :userId")
    List<PostReaction> findAllByUser(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PostReaction r WHERE r.userId = :userId")
    int deleteAllByUser(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PostReaction r WHERE r.postId IN :postIds")
    int deleteAllByPostIdIn(@Param("postIds") Collection<UUID> postIds);

    /**
     * Bảng media_reactions chưa có entity nên xoá bằng native query.
     * (Chỉ chạy trên PostgreSQL; test H2 không có bảng này.)
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM content.media_reactions WHERE user_id = :userId", nativeQuery = true)
    int deleteMediaReactionsByUser(@Param("userId") UUID userId);
}
