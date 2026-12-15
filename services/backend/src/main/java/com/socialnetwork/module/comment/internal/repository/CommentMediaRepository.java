package com.socialnetwork.module.comment.internal.repository;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.comment.internal.entity.CommentMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CommentMediaRepository
        extends JpaRepository<CommentMedia, UUID> {

    List<CommentMedia> findByCommentIdOrderBySortOrderAsc(
            UUID commentId
    );

    List<CommentMedia> findByCommentIdInOrderByCommentIdAscSortOrderAsc(
            Collection<UUID> commentIds
    );

    void deleteByCommentId(UUID commentId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CommentMedia m WHERE m.commentId IN :commentIds")
    int deleteAllByCommentIdIn(@Param("commentIds") Collection<UUID> commentIds);
}
