package com.socialnetwork.module.relationship.internal.repository;

import com.socialnetwork.module.relationship.internal.entity.Block;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface BlockRepository extends JpaRepository<Block, Block.Key> {

    boolean existsByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    @Query("""
            SELECT COUNT(b) > 0 FROM Block b
            WHERE (b.blockerId = :a AND b.blockedId = :b)
               OR (b.blockerId = :b AND b.blockedId = :a)
            """)
    boolean existsBetween(@Param("a") UUID a, @Param("b") UUID b);

    /** Người mình chặn + người chặn mình */
    @Query("""
            SELECT CASE WHEN b.blockerId = :userId THEN b.blockedId ELSE b.blockerId END
            FROM Block b
            WHERE b.blockerId = :userId OR b.blockedId = :userId
            """)
    List<UUID> findBlockedEitherWay(@Param("userId") UUID userId);

    Page<Block> findByBlockerIdOrderByCreatedAtDesc(UUID blockerId, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Block b WHERE b.blockerId = :blocker AND b.blockedId = :blocked")
    int deletePair(@Param("blocker") UUID blocker, @Param("blocked") UUID blocked);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Block b WHERE b.blockerId = :userId OR b.blockedId = :userId")
    int deleteAllByUser(@Param("userId") UUID userId);
}