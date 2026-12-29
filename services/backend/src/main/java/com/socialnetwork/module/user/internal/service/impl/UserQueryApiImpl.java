package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.module.user.api.UserCredentials;
import com.socialnetwork.module.user.api.UserProfileView;
import com.socialnetwork.module.user.api.UserQueryApi;
import com.socialnetwork.module.user.api.UserSummary;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.entity.UserProfile;
import com.socialnetwork.module.user.internal.repository.UserProfileRepository;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserQueryApiImpl implements UserQueryApi {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSummaryCache summaryCache;

    @Override
    public Optional<UserCredentials> findCredentialsByLogin(String emailOrPhone) {
        if (emailOrPhone == null || emailOrPhone.isBlank()) {
            return Optional.empty();
        }
        return userRepository
                .findByEmailOrPhone(emailOrPhone, emailOrPhone)
                .map(user -> new UserCredentials(
                        user.getId(),
                        user.getUsername(),
                        user.getPasswordHash(),
                        user.getRole(),
                        user.getStatus()
                ));
    }

    @Override
    public Optional<UserSummary> findSummary(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(findSummaries(List.of(userId)).get(userId));
    }

    @Override
    public Map<UUID, UserSummary> findSummaries(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        List<UUID> ids = userIds.stream().distinct().toList();
        Map<UUID, UserSummary> found = summaryCache.summaries.getAll(ids, this::loadSummaries);

        // Giữ thứ tự như danh sách truyền vào; user không tồn tại thì không có trong kết quả
        Map<UUID, UserSummary> result = new LinkedHashMap<>();
        for (UUID id : ids) {
            UserSummary s = found.get(id);
            if (s != null) {
                result.put(id, s);
            }
        }
        return result;
    }

    private Map<UUID, UserSummary> loadSummaries(List<UUID> ids) {
        Map<UUID, UserProfile> profiles = userProfileRepository.findAllById(ids)
                .stream()
                .collect(Collectors.toMap(UserProfile::getUserId, Function.identity()));

        Map<UUID, UserSummary> result = new LinkedHashMap<>();
        for (User user : userRepository.findAllById(ids)) {
            UserProfile profile = profiles.get(user.getId());
            result.put(user.getId(), new UserSummary(
                    user.getId(),
                    user.getUsername(),
                    profile != null ? profile.getFullName() : null,
                    profile != null ? profile.getAvatarFileId() : null
            ));
        }
        return result;
    }

    @Override
    public Optional<UserCredentials> findCredentialsById(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository
                .findById(userId)
                .map(user -> new UserCredentials(
                        user.getId(),
                        user.getUsername(),
                        user.getPasswordHash(),
                        user.getRole(),
                        user.getStatus()
                ));
    }

    @Override
    public Optional<UserProfileView> findProfile(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return userRepository.findById(userId).map(user -> {
            UserProfile p = userProfileRepository.findById(userId).orElse(null);
            return new UserProfileView(
                    user.getId(),
                    user.getUsername(),
                    user.getStatus(),
                    p == null ? null : p.getFullName(),
                    p == null ? null : p.getAvatarFileId(),
                    p == null ? null : p.getCoverFileId(),
                    p == null ? null : p.getBio(),
                    p == null ? null : p.getWebsite(),
                    p == null ? null : p.getLocation(),
                    p == null ? null : p.getBirthDate()
            );
        });
    }
}
