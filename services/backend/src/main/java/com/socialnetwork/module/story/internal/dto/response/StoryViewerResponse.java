package com.socialnetwork.module.story.internal.dto.response;

import java.time.Instant;

public record StoryViewerResponse(StoryAuthorResponse user, Instant viewedAt) {}
