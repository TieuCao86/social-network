package com.socialnetwork.module.comment.repository;

import com.socialnetwork.module.comment.entity.Comment;
import com.socialnetwork.module.comment.entity.CommentStatus;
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
}