package com.socialnetwork.module.relationship.internal.mapper;

import com.socialnetwork.module.relationship.internal.dto.response.FriendshipResponse;
import com.socialnetwork.module.relationship.internal.entity.Friendship;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FriendshipMapper {

    @Mapping(target = "friendshipId", source = "id")
    FriendshipResponse toResponse(Friendship friendship);
}