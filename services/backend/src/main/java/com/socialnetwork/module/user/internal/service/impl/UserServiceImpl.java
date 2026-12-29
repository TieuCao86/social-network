package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.user.api.event.UserDeleted;
import com.socialnetwork.module.user.api.RelationshipStatusLookup;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.event.UserPasswordChanged;
import com.socialnetwork.module.user.internal.dto.request.ChangePasswordRequest;
import com.socialnetwork.module.user.internal.dto.request.UserProfileUpdateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import com.socialnetwork.module.user.internal.dto.request.UserSettingUpdateRequest;
import com.socialnetwork.module.user.internal.dto.response.UserSearchResponse;
import com.socialnetwork.module.user.internal.dto.response.UserSettingResponse;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.entity.UserProfile;
import com.socialnetwork.module.user.internal.entity.UserSetting;
import com.socialnetwork.module.user.internal.mapper.UserMapper;
import com.socialnetwork.module.user.internal.repository.UserProfileRepository;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.repository.UserSettingRepository;
import com.socialnetwork.module.user.internal.service.UserService;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSettingRepository userSettingRepository;

    private final RelationshipStatusLookup relationshipStatusLookup;
    private final ApplicationEventPublisher eventPublisher;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserSummaryCache summaryCache;

    @Override
    @Transactional
    public UserResponse createUser(UserCreateRequest request) {

        String email = request.getEmail() != null
                ? request.getEmail().trim().toLowerCase()
                : null;

        String phone = request.getPhone() != null
                ? request.getPhone().trim()
                : null;

        String username = request.getUsername().trim();

        if (email != null && email.isBlank()) {
            email = null;
        }

        if (phone != null && phone.isBlank()) {
            phone = null;
        }

        // Email hoặc Phone bắt buộc phải có một
        if (email == null && phone == null) {
            throw new BusinessException(
                    ErrorCode.EMAIL_OR_PHONE_REQUIRED
            );
        }

        // Kiểm tra Username
        if (userRepository.existsByUsername(username)) {
            throw new BusinessException(
                    ErrorCode.USERNAME_ALREADY_EXISTS
            );
        }

        // Kiểm tra Email
        if (email != null && userRepository.existsByEmail(email)) {
            throw new BusinessException(
                    ErrorCode.EMAIL_ALREADY_EXISTS
            );
        }

        // Kiểm tra Phone
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new BusinessException(
                    ErrorCode.PHONE_ALREADY_EXISTS
            );
        }

        User user = userMapper.toEntity(request);

        user.setUsername(username);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword())
        );

        // Lưu User
        user = userRepository.saveAndFlush(user);

        // Tạo Profile
        UserProfile profile = userProfileRepository.save(
                UserProfile.builder()
                        .userId(user.getId())
                        .build()
        );

        // Tạo Setting
        userSettingRepository.save(
                UserSetting.builder()
                        .userId(user.getId())
                        .build()
        );

        return userMapper.toResponse(user, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUserProfile(UUID userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.USER_NOT_FOUND)
                );

        UserProfile profile = userProfileRepository.findById(userId)
                .orElse(null);

        return userMapper.toResponse(user, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSearchResponse> searchUsers(
            UUID currentUserId,
            String keyword,
            Pageable pageable
    ) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return Page.empty(pageable);
        }

        String searchKeyword = keyword.trim();

        Set<UUID> excludedUserIds =
                new HashSet<>(relationshipStatusLookup.blockedUserIds(currentUserId));
        excludedUserIds.add(currentUserId);
        // Người tắt "Cho phép tìm kiếm tôi" không xuất hiện trong kết quả
        excludedUserIds.addAll(userSettingRepository.findUserIdsHiddenFromSearch());

        return userRepository
                .searchUsers(excludedUserIds, searchKeyword, pageable)
                .map(user -> {

                    String relationshipStatus =
                            relationshipStatusLookup.statusBetween(
                                    currentUserId,
                                    user.getId()
                            );

                    UserProfile profile =
                            userProfileRepository.findById(user.getId())
                                    .orElse(null);

                    return userMapper.toSearchResponse(
                            user,
                            profile,
                            relationshipStatus
                    );
                });
    }

    @Override
    @Transactional
    public UserResponse updateProfile(
            UUID userId,
            UserProfileUpdateRequest request
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.USER_NOT_FOUND)
                );

        UserProfile profile = userProfileRepository.findById(userId)
                .orElseGet(() ->
                        UserProfile.builder()
                                .userId(userId)
                                .build()
                );

        profile.setFullName(request.getFullName());
        profile.setBio(request.getBio());
        profile.setWebsite(request.getWebsite());
        profile.setLocation(request.getLocation());
        profile.setBirthDate(request.getBirthDate());

        if (request.getAvatarFileId() != null) {
            profile.setAvatarFileId(request.getAvatarFileId());
        }

        if (request.getCoverFileId() != null) {
            profile.setCoverFileId(request.getCoverFileId());
        }

        profile = userProfileRepository.save(profile);
        summaryCache.evict(userId);

        return userMapper.toResponse(user, profile);
    }

    // ============================================================
    // DELETE ACCOUNT
    // ============================================================

    @Override
    @Transactional
    public void deleteAccount(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // Chỉ xoá dữ liệu của module user. Bài viết, bạn bè, comment, file...
        // do module sở hữu tự xoá khi nhận event UserDeleted (không còn ON DELETE CASCADE).
        userProfileRepository.findById(userId).ifPresent(userProfileRepository::delete);
        userSettingRepository.findById(userId).ifPresent(userSettingRepository::delete);
        userRepository.delete(user);
        summaryCache.evict(userId);

        eventPublisher.publishEvent(new UserDeleted(userId, Instant.now()));
    }

    @Override
    @Transactional
    public void resetPassword(UUID userId, String rawNewPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        user.setPasswordHash(passwordEncoder.encode(rawNewPassword));
        userRepository.save(user);

        eventPublisher.publishEvent(new UserPasswordChanged(userId, Instant.now()));
    }

    @Override
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        // Kiểm tra rẻ trước, chưa cần chạm DB
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_CONFIRMATION_FAILED);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.PASSWORD_INCORRECT);
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.PASSWORD_SAME_AS_OLD);
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        // Module auth nghe event này để thu hồi mọi refresh token (đăng xuất mọi thiết bị)
        eventPublisher.publishEvent(new UserPasswordChanged(userId, Instant.now()));
    }

    // ============================================================
    // SETTINGS
    // ============================================================

    @Override
    @Transactional
    public UserSettingResponse getSettings(UUID userId) {
        return toSettingResponse(findOrCreateSetting(userId));
    }

    @Override
    @Transactional
    public UserSettingResponse updateSettings(UUID userId, UserSettingUpdateRequest r) {
        UserSetting s = findOrCreateSetting(userId);

        if (r.privateAccount() != null) s.setPrivateAccount(r.privateAccount());
        if (r.allowTagging() != null)   s.setAllowTagging(r.allowTagging());
        if (r.language() != null)       s.setLanguage(r.language());
        if (r.theme() != null)          s.setTheme(r.theme());
        if (r.messagePrivacy() != null) s.setMessagePrivacy(r.messagePrivacy());
        if (r.searchable() != null)     s.setSearchable(r.searchable());
        if (r.notifyReactions() != null)      s.setNotifyReactions(r.notifyReactions());
        if (r.notifyComments() != null)       s.setNotifyComments(r.notifyComments());
        if (r.notifyFriendRequests() != null) s.setNotifyFriendRequests(r.notifyFriendRequests());
        if (r.notifyFollowers() != null)      s.setNotifyFollowers(r.notifyFollowers());
        if (r.notifyMentions() != null)       s.setNotifyMentions(r.notifyMentions());
        if (r.notifyShares() != null)         s.setNotifyShares(r.notifyShares());

        UserSettingResponse saved = toSettingResponse(userSettingRepository.save(s));
        summaryCache.evictSettings(userId);
        return saved;
    }

    /** User tạo trước khi có bảng settings sẽ chưa có dòng → tạo mặc định */
    private UserSetting findOrCreateSetting(UUID userId) {
        return userSettingRepository.findById(userId)
                .orElseGet(() -> userSettingRepository.save(
                        UserSetting.builder().userId(userId).build()));
    }

    private UserSettingResponse toSettingResponse(UserSetting s) {
        return new UserSettingResponse(
                s.isPrivateAccount(), s.isAllowTagging(), s.getLanguage(), s.getTheme(),
                s.getMessagePrivacy(), s.isSearchable(),
                s.isNotifyReactions(), s.isNotifyComments(), s.isNotifyFriendRequests(),
                s.isNotifyFollowers(), s.isNotifyMentions(), s.isNotifyShares());
    }
}
