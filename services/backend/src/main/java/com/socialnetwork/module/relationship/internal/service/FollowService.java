package com.socialnetwork.module.relationship.internal.service;

import com.socialnetwork.module.relationship.internal.dto.response.FollowResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface FollowService {

    FollowResponse follow(UUID currentUserId, UUID targetUserId);

    void unfollow(UUID currentUserId, UUID targetUserId);

    boolean isFollowing(UUID currentUserId, UUID targetUserId);

    /** Người mình đang theo dõi */
    Page<UserCardResponse> getFollowing(UUID me, Pageable pageable);

    /** Người đang theo dõi mình */
    Page<UserCardResponse> getFollowers(UUID me, Pageable pageable);

    long countFollowing(UUID userId);

    long countFollowers(UUID userId);
}