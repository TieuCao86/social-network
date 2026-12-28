package com.socialnetwork.module.post.internal.mapper;

import com.socialnetwork.module.post.internal.dto.response.MediaItemResponse;
import com.socialnetwork.module.post.internal.dto.response.PostAuthorResponse;
import com.socialnetwork.module.post.internal.dto.response.PostResponse;
import com.socialnetwork.module.post.internal.entity.Post;
import com.socialnetwork.module.post.internal.entity.PostMedia;
import com.socialnetwork.module.user.api.UserSummary;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PostMapper {

    @Mapping(target = "postId", source = "post.id")
    @Mapping(target = "mediaList", source = "mediaList")
    @Mapping(target = "totalReactions", source = "post.reactionCount")
    @Mapping(target = "commentCount", source = "post.commentCount")
    @Mapping(target = "currentUserReaction", ignore = true)
    @Mapping(target = "savedByMe", ignore = true)
    @Mapping(target = "topReactions", ignore = true)
    @Mapping(target = "shareCount", source = "post.shareCount")
    @Mapping(target = "sharedPost", ignore = true)
    @Mapping(target = "sharedPostUnavailable", ignore = true)
    PostResponse toResponse(
            Post post,
            List<PostMedia> mediaList
    );

    @Mapping(target = "postId", source = "id")
    @Mapping(target = "mediaList", ignore = true)
    @Mapping(target = "totalReactions", source = "reactionCount")
    @Mapping(target = "commentCount", source = "commentCount")
    @Mapping(target = "currentUserReaction", ignore = true)
    @Mapping(target = "topReactions", ignore = true)
    @Mapping(target = "savedByMe", ignore = true)
    @Mapping(target = "shareCount", source = "shareCount")
    @Mapping(target = "sharedPost", ignore = true)
    @Mapping(target = "sharedPostUnavailable", ignore = true)
    PostResponse toResponse(Post post);

    List<MediaItemResponse> toMediaResponseList(
            List<PostMedia> mediaList
    );

    @Mapping(target = "mediaId", source = "id")
    @Mapping(target = "url", ignore = true)
    MediaItemResponse toMediaResponse(PostMedia postMedia);

    @Mapping(target = "avatarUrl", ignore = true)
    PostAuthorResponse toAuthorResponse(UserSummary user);
}
