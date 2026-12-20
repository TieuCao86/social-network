package com.socialnetwork.module.relationship.internal.service;

import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface BlockService {
    void block(UUID currentUserId, UUID targetUserId);
    void unblock(UUID currentUserId, UUID targetUserId);
    Page<UserCardResponse> getBlockedUsers(UUID currentUserId, Pageable pageable);
}