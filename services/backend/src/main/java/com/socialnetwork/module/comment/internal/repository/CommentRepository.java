package com.socialnetwork.module.comment.internal.repository;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.comment.internal.entity.Comment;
import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommentRepository
        extends JpaRepository<Comment, UUID> {

    // Comment gốc của bài viết
    Page<Comment> findByPostIdAndParentIdIsNullAndStatusOrderByCreatedAtAsc(
            UUID postId,
            CommentStatus status,
            Pageable pageable
    );

    // Reply trực tiếp của comment
    Page<Comment> findByParentIdAndStatusOrderByCreatedAtAsc(
            UUID parentId,
            CommentStatus status,
            Pageable pageable
    );

    // Comment của một user
    Page<Comment> findByUserIdAndStatusOrderByCreatedAtAsc(
            UUID userId,
            CommentStatus status,
            Pageable pageable
    );

    // Tổng tất cả comment + reply của post
    long countByPostIdAndStatus(
            UUID postId,
            CommentStatus status
    );

    // Tổng reply trực tiếp của comment
    long countByParentIdAndStatus(
            UUID parentId,
            CommentStatus status
    );

    // Khóa dòng comment khi xóa: 2 request xóa cùng lúc (bấm đúp) sẽ xếp hàng,
    // request sau thấy DELETED nên không trừ bộ đếm comment_count lần thứ hai.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Comment c WHERE c.id = :id")
    Optional<Comment> findByIdForUpdate(@Param("id") UUID id);

    // Đếm reply ACTIVE của NHIỀU comment cha trong một query (GROUP BY).
    // Comment cha không có reply sẽ không xuất hiện trong kết quả (coi như 0).
    @Query("""
            SELECT c.parentId AS parentId, COUNT(c) AS total
              FROM Comment c
             WHERE c.parentId IN :parentIds
               AND c.status = :status
             GROUP BY c.parentId
            """)
    List<ReplyCountView> countRepliesByParentIds(
            @Param("parentIds") Collection<UUID> parentIds,
            @Param("status") CommentStatus status
    );

    interface ReplyCountView {
        UUID getParentId();

        Long getTotal();
    }

    @Query("SELECT c.id FROM Comment c WHERE c.userId = :userId")
    List<UUID> findIdsByUserId(@Param("userId") UUID userId);

    @Query("SELECT c.id FROM Comment c WHERE c.postId IN :postIds")
    List<UUID> findIdsByPostIdIn(@Param("postIds") Collection<UUID> postIds);

    @Query("SELECT c.id FROM Comment c WHERE c.parentId IN :parentIds")
    List<UUID> findIdsByParentIdIn(@Param("parentIds") Collection<UUID> parentIds);

    /** Số comment theo bài, chỉ tính các comment trong {@code ids} có status cho trước. */
    @Query("""
            SELECT c.postId AS postId, COUNT(c) AS total
              FROM Comment c
             WHERE c.id IN :ids
               AND c.status = :status
             GROUP BY c.postId
            """)
    List<PostCountView> countByPostAmongIds(
            @Param("ids") Collection<UUID> ids,
            @Param("status") CommentStatus status
    );

    interface PostCountView {
        UUID getPostId();

        Long getTotal();
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Comment c WHERE c.id IN :ids")
    int deleteAllByIdIn(@Param("ids") Collection<UUID> ids);

    // Comment gốc:
    // - ACTIVE: luôn hiển thị.
    // - DELETED: chỉ hiển thị nếu vẫn còn reply ACTIVE.
    @Query("""
        SELECT c
          FROM Comment c
         WHERE c.postId = :postId
           AND c.parentId IS NULL
           AND (
                c.status = :activeStatus
                OR (
                    c.status = :deletedStatus
                    AND EXISTS (
                        SELECT r.id
                          FROM Comment r
                         WHERE r.parentId = c.id
                           AND r.status = :activeStatus
                    )
                )
           )
         ORDER BY c.createdAt ASC
        """)
    Page<Comment> findVisibleRootComments(
            @Param("postId") UUID postId,
            @Param("activeStatus") CommentStatus activeStatus,
            @Param("deletedStatus") CommentStatus deletedStatus,
            Pageable pageable
    );
}
