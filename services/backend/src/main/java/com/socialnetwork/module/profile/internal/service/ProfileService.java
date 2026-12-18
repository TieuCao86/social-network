package com.socialnetwork.module.profile.internal.service;

import com.socialnetwork.module.profile.internal.dto.ProfileResponse;

import java.util.UUID;

public interface ProfileService {
    ProfileResponse getProfile(UUID viewerId, UUID targetUserId);


}
