package com.socialnetwork.module.story.internal.dto.response;

import java.util.List;

/** Tin của 1 người, cũ trước mới sau. hasUnseen: còn tin mình chưa xem */
public record StoryGroupResponse(StoryAuthorResponse author, List<StoryResponse> stories, boolean hasUnseen) {}
