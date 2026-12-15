package com.socialnetwork.module.comment.internal.dto.response;

import lombok.*;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentAuthorResponse {

    private UUID userId;

    private String username;

    private String fullName;

    private UUID avatarFileId;
}