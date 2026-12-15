package com.socialnetwork.module.comment.internal.dto.response;

import com.socialnetwork.module.comment.internal.entity.CommentStatus;
import lombok.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentResponse {

    private UUID commentId;

    private UUID postId;

    private CommentAuthorResponse author;

    private UUID parentId;

    private String content;

    private CommentStatus status;

    private List<CommentMediaResponse> mediaList;

    private long replyCount;

    private Instant createdAt;

    private Instant updatedAt;
}