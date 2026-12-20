package com.socialnetwork.module.relationship.internal.service;

import com.socialnetwork.module.relationship.internal.dto.response.BlockedUserResponse;
import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.dto.response.UserCardResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface FriendshipService {

    FriendshipResponse sendRequest(UUID currentUserId, UUID targetUserId);
    FriendshipResponse acceptRequest(UUID currentUserId, UUID requesterId);
    void rejectRequest(UUID currentUserId, UUID requesterId);
    void cancelRequest(UUID currentUserId, UUID targetUserId);
    void unfriend(UUID currentUserId, UUID friendId);

    Page<UserCardResponse> getFriends(UUID me, Pageable pageable);
    Page<UserCardResponse> getReceivedRequests(UUID me, Pageable pageable);
    Page<UserCardResponse> getSentRequests(UUID me, Pageable pageable);
    List<UserCardResponse> getSuggestions(UUID me, int limit);

    long countFriends(UUID userId);
}