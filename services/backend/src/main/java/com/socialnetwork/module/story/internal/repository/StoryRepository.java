package com.socialnetwork.module.story.internal.repository;

import com.socialnetwork.module.story.internal.entity.Story;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StoryRepository extends JpaRepository<Story, UUID> {

    /** Tin còn hạn của các tác giả, cũ trước mới sau (đúng thứ tự xem) */
    @Query("""
            SELECT s FROM Story s
            WHERE s.authorId IN :authorIds AND s.expiresAt > :now
            ORDER BY s.createdAt ASC, s.id ASC
            """)
    List<Story> findActiveByAuthors(@Param("authorIds") Collection<UUID> authorIds, @Param("now") Instant now);

    long countByAuthorIdAndExpiresAtAfter(UUID authorId, Instant now);
}
