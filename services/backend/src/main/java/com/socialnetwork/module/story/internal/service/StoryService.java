package com.socialnetwork.module.story.internal.service;

import com.socialnetwork.module.story.internal.dto.request.StoryCreateRequest;
import com.socialnetwork.module.story.internal.dto.response.StoryGroupResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryResponse;
import com.socialnetwork.module.story.internal.dto.response.StoryViewerResponse;

import java.util.List;
import java.util.UUID;

public interface StoryService {

    StoryResponse create(UUID me, StoryCreateRequest request);

    /** Tin của mình + bạn bè + người mình theo dõi. Mình đứng đầu, rồi nhóm còn tin chưa xem. */
    List<StoryGroupResponse> getFeed(UUID me);

    void markViewed(UUID me, UUID storyId);

    List<StoryViewerResponse> getViewers(UUID me, UUID storyId);

    void delete(UUID me, UUID storyId);
}
