package com.socialnetwork.module.profile.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.post.api.PostQueryApi;
import com.socialnetwork.module.profile.internal.dto.ProfileResponse;
import com.socialnetwork.module.profile.internal.service.ProfileService;
import com.socialnetwork.module.relationship.api.GraphQueryApi;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import com.socialnetwork.module.relationship.api.SocialStats;
import com.socialnetwork.module.user.api.UserProfileView;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileServiceImpl implements ProfileService {

    private final UserQueryApi userQueryApi;
    private final GraphQueryApi graphQueryApi;
    private final PostQueryApi postQueryApi;
    private final FileQueryApi fileQueryApi;

    @Override
    public ProfileResponse getProfile(UUID viewerId, UUID targetUserId) {

        UserProfileView user = userQueryApi.findProfile(targetUserId)
                .orElseThrow(ProfileServiceImpl::notFound);

        boolean self = viewerId.equals(targetUserId);

        RelationshipStatus relationship = null;
        if (!self) {
            if (user.status() != UserStatus.ACTIVE) {
                throw notFound();
            }
            relationship = graphQueryApi.getRelationshipStatus(viewerId, targetUserId);
            if (relationship == RelationshipStatus.BLOCKING
                    || relationship == RelationshipStatus.BLOCKED_BY) {
                throw notFound();
            }
        }

        SocialStats stats = graphQueryApi.getSocialStats(targetUserId);
        long postCount = postQueryApi.countVisiblePosts(viewerId, targetUserId);

        return ProfileResponse.builder()
                .userId(user.userId())
                .username(user.username())
                .fullName(user.fullName())
                .avatarUrl(fileQueryApi.urlOf(user.avatarFileId()))
                .coverUrl(fileQueryApi.urlOf(user.coverFileId()))
                .bio(user.bio())
                .website(user.website())
                .location(user.location())
                .birthDate(self ? user.birthDate() : null)
                .friendCount(stats.friends())
                .followerCount(stats.followers())
                .followingCount(stats.following())
                .postCount(postCount)
                .self(self)
                .relationshipStatus(relationship)
                .build();
    }

    // Một lỗi chung cho "không tồn tại", "bị khóa" và "bị chặn", để không lộ thông tin
    private static BusinessException notFound() {
        return new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
    }
}
