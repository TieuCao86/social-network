package com.socialnetwork.module.post.internal.service;

import com.socialnetwork.module.post.internal.dto.response.ReactionResponse;
import com.socialnetwork.module.post.internal.dto.response.ReactionUserResponse;
import com.socialnetwork.module.post.api.ReactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface PostReactionService {

    ReactionResponse toggleReaction(UUID postId, UUID currentUserId, ReactionType type);

    Page<ReactionUserResponse> getPostReactions(UUID postId, UUID viewerId, ReactionType type, Pageable pageable);
}