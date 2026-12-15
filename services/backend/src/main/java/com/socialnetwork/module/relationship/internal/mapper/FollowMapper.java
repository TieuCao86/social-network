package com.socialnetwork.module.relationship.internal.mapper;

import com.socialnetwork.module.relationship.internal.dto.response.FollowResponse;
import com.socialnetwork.module.relationship.internal.entity.Follow;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface FollowMapper {

    @Mapping(target = "followId", source = "id")
    FollowResponse toResponse(Follow follow);
}