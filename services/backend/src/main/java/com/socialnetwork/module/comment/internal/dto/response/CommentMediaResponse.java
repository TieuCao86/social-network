package com.socialnetwork.module.comment.internal.dto.response;

import com.socialnetwork.module.file.api.MediaType;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentMediaResponse {

    private UUID mediaId;

    private UUID fileId;

    private MediaType type;

    private int sortOrder;
}