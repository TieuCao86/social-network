package com.socialnetwork.module.post.internal.dto.response;

import com.socialnetwork.module.file.api.MediaType;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class MediaItemResponse {

    private UUID mediaId;

    private UUID fileId;

    private MediaType type;

    private int sortOrder;

    private long reactionCount;

    private String url;
}
