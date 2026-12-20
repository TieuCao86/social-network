package com.socialnetwork.module.relationship.internal.repository;

import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;

import com.socialnetwork.module.relationship.internal.entity.Follow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FollowRepository extends JpaRepository<Follow, UUID> {

    // ============================================================
    // CHECK / FIND RELATIONSHIP
    // ============================================================

    Optional<Follow> findByFollowerIdAndFollowingId(UUID followerId, UUID followingId);

    boolean existsByFollowerIdAndFollowingId(UUID followerId, UUID followingId);

    void deleteByFollowerIdAndFollowingId(
            UUID followerId,
            UUID followingId
    );

    // ============================================================
    // FOLLOWING (Những người mà user đang follow)
    // ============================================================

    Page<Follow> findByFollowerId(UUID followerId, Pageable pageable);

    // ============================================================
    // FOLLOWERS (Những người đang follow user)
    // ============================================================

    Page<Follow> findByFollowingId(UUID followingId, Pageable pageable);

    // ============================================================
    // COUNT
    // ============================================================

    long countByFollowerId(UUID followerId);

    long countByFollowingId(UUID followingId);

    /** Xoá mọi lượt follow có user tham gia (dùng khi xoá user). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM Follow f
             WHERE f.followerId = :userId
                OR f.followingId = :userId
            """)
    int deleteAllInvolving(@Param("userId") UUID userId);

    @Query("SELECT f.followingId FROM Follow f WHERE f.followerId = :userId")
    List<UUID> findFollowingIds(@Param("userId") UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        DELETE FROM Follow f
        WHERE (f.followerId = :a AND f.followingId = :b)
           OR (f.followerId = :b AND f.followingId = :a)
        """)
    int deleteBetween(@Param("a") UUID a, @Param("b") UUID b);
}
