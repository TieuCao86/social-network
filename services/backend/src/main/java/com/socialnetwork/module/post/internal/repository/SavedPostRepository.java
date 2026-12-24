package com.socialnetwork.module.post.internal.repository;

import com.socialnetwork.module.post.internal.entity.SavedPost;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SavedPostRepository extends JpaRepository<SavedPost, UUID> {

    boolean existsByUserIdAndPostId(UUID userId, UUID postId);

    @Modifying
    @Query("DELETE FROM SavedPost s WHERE s.userId = :userId AND s.postId = :postId")
    int deleteByUserIdAndPostId(@Param("userId") UUID userId, @Param("postId") UUID postId);

    /** Bài nào trong danh sách đã được user lưu (cho cờ savedByMe) */
    @Query("SELECT s.postId FROM SavedPost s WHERE s.userId = :userId AND s.postId IN :postIds")
    List<UUID> findSavedPostIds(@Param("userId") UUID userId, @Param("postIds") Collection<UUID> postIds);

    /** Bài đã lưu, lưu gần nhất trước, phân trang theo (created_at, id) của dòng lưu */
    @Query("""
            SELECT s FROM SavedPost s
            WHERE s.userId = :userId
              AND (s.createdAt < :beforeAt OR (s.createdAt = :beforeAt AND s.id < :beforeId))
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<SavedPost> findPage(@Param("userId") UUID userId,
                             @Param("beforeAt") Instant beforeAt,
                             @Param("beforeId") UUID beforeId,
                             Pageable pageable);
}
