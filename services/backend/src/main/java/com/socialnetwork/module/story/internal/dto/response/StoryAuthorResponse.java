package com.socialnetwork.module.story.internal.dto.response;

import java.util.UUID;

public record StoryAuthorResponse(UUID userId, String username, String fullName, String avatarUrl) {}
