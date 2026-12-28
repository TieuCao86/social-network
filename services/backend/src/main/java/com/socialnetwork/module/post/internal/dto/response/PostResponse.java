package com.socialnetwork.module.post.internal.dto.response;

import com.socialnetwork.module.post.internal.entity.enums.PostVisibility;
import com.socialnetwork.module.post.api.ReactionType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class PostResponse {

    private UUID postId;

    private PostAuthorResponse author;

    private String content;

    private PostVisibility visibility;

    private long totalReactions;

    private long commentCount;

    private long shareCount;

    private ReactionType currentUserReaction;

    private List<ReactionType> topReactions;

    private List<MediaItemResponse> mediaList;

    private boolean savedByMe;
    /** Bài gốc nếu đây là bài chia sẻ (null nếu không phải, hoặc bài gốc không còn xem được) */
    private PostResponse sharedPost;
    /** true: đây là bài chia sẻ nhưng bài gốc đã bị xoá hoặc không còn quyền xem */
    private boolean sharedPostUnavailable;

    private Instant createdAt;

    private Instant updatedAt;
}