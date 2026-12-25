package com.socialnetwork.module.story.internal.repository;

import com.socialnetwork.module.story.internal.entity.StoryView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StoryViewRepository extends JpaRepository<StoryView, StoryView.Id> {

    @Query("SELECT v.id.storyId FROM StoryView v WHERE v.id.viewerId = :viewer AND v.id.storyId IN :storyIds")
    List<UUID> findViewedStoryIds(@Param("viewer") UUID viewer, @Param("storyIds") Collection<UUID> storyIds);

    /** [storyId, count] — không tính lượt xem của chính tác giả */
    @Query("""
            SELECT v.id.storyId, COUNT(v) FROM StoryView v
            WHERE v.id.storyId IN :storyIds AND v.id.viewerId <> :author
            GROUP BY v.id.storyId
            """)
    List<Object[]> countViews(@Param("storyIds") Collection<UUID> storyIds, @Param("author") UUID author);

    @Query("""
            SELECT v FROM StoryView v
            WHERE v.id.storyId = :storyId AND v.id.viewerId <> :author
            ORDER BY v.viewedAt DESC
            """)
    List<StoryView> findViewers(@Param("storyId") UUID storyId, @Param("author") UUID author);
}
