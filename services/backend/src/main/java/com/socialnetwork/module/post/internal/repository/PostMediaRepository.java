package com.socialnetwork.module.post.internal.repository;

import java.util.Collection;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.post.internal.entity.PostMedia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PostMediaRepository extends JpaRepository<PostMedia, UUID> {

    List<PostMedia> findByPostIdOrderBySortOrderAsc(UUID postId);

    List<PostMedia> findByPostIdInOrderByPostIdAscSortOrderAsc(
            List<UUID> postIds
    );

    void deleteByPostId(UUID postId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PostMedia m WHERE m.postId IN :postIds")
    int deleteAllByPostIdIn(@Param("postIds") Collection<UUID> postIds);
}
