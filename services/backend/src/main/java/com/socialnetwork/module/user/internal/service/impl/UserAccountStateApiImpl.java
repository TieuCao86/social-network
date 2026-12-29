package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.module.user.api.BanInfo;
import com.socialnetwork.module.user.api.NotificationCategory;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import com.socialnetwork.module.user.api.UserPrivacy;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.entity.UserSetting;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.repository.UserSettingRepository;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache.SettingsSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserAccountStateApiImpl implements UserAccountStateApi {

    /** Người chưa xác minh: kiểm tra lại DB sau ngần này ms (người đã xác minh nhớ luôn) */
    static final long PENDING_RECHECK_MS = 30_000;

    private final UserRepository userRepository;
    private final UserSettingRepository settingRepository;
    private final UserSummaryCache cache;

    /** userId → true (đã xác minh / không cần) hoặc thời điểm hết hạn của kết quả "đang chờ" */
    private final Set<UUID> verified = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> pendingUntil = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------ xác minh email

    @Override
    @Transactional(readOnly = true)
    public boolean isEmailVerificationPending(UUID userId) {
        if (userId == null || verified.contains(userId)) {
            return false;
        }
        Long until = pendingUntil.get(userId);
        if (until != null && until > System.currentTimeMillis()) {
            return true;
        }
        boolean pending = userRepository.findById(userId)
                .map(u -> u.getEmail() != null && !u.isEmailVerified())
                .orElse(false);
        if (pending) {
            pendingUntil.put(userId, System.currentTimeMillis() + PENDING_RECHECK_MS);
        } else {
            pendingUntil.remove(userId);
            verified.add(userId);
        }
        return pending;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> findEmail(UUID userId) {
        return userRepository.findById(userId).map(User::getEmail).filter(e -> !e.isBlank());
    }

    @Override
    @Transactional
    public void markEmailVerified(UUID userId) {
        userRepository.findById(userId).ifPresent(u -> {
            u.setEmailVerified(true);
            userRepository.save(u);
        });
        pendingUntil.remove(userId);
        verified.add(userId);
    }

    // ------------------------------------------------------------------ khoá tài khoản

    @Override
    @Transactional
    public Optional<BanInfo> findActiveBan(UUID userId) {
        User u = userRepository.findById(userId).orElse(null);
        if (u == null || u.getStatus() != UserStatus.BANNED) {
            return Optional.empty();
        }
        if (u.getBannedUntil() != null && !u.getBannedUntil().isAfter(Instant.now())) {
            // Hết hạn khoá → tự mở
            u.setStatus(UserStatus.ACTIVE);
            u.setBannedUntil(null);
            u.setBanReason(null);
            userRepository.save(u);
            return Optional.empty();
        }
        return Optional.of(new BanInfo(u.getBannedUntil(), u.getBanReason()));
    }

    // ------------------------------------------------------------------ cài đặt

    @Override
    @Transactional(readOnly = true)
    public UserPrivacy findPrivacy(UUID userId) {
        return snapshot(userId).privacy();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean mutesNotification(UUID userId, NotificationCategory category) {
        return category != null && snapshot(userId).muted().contains(category);
    }

    private SettingsSnapshot snapshot(UUID userId) {
        return cache.settings.get(userId, id -> settingRepository.findById(id)
                .map(UserAccountStateApiImpl::toSnapshot)
                .orElse(new SettingsSnapshot(UserPrivacy.DEFAULT, java.util.Set.of())));
    }

    private static SettingsSnapshot toSnapshot(UserSetting x) {
        java.util.EnumSet<NotificationCategory> muted = java.util.EnumSet.noneOf(NotificationCategory.class);
        if (!x.isNotifyReactions()) muted.add(NotificationCategory.REACTIONS);
        if (!x.isNotifyComments()) muted.add(NotificationCategory.COMMENTS);
        if (!x.isNotifyFriendRequests()) muted.add(NotificationCategory.FRIEND_REQUESTS);
        if (!x.isNotifyFollowers()) muted.add(NotificationCategory.FOLLOWERS);
        if (!(x.isNotifyMentions() && x.isAllowTagging())) muted.add(NotificationCategory.MENTIONS);
        if (!x.isNotifyShares()) muted.add(NotificationCategory.SHARES);
        return new SettingsSnapshot(
                new UserPrivacy(x.getMessagePrivacy(), x.isSearchable(), x.isAllowTagging()),
                java.util.Set.copyOf(muted));
    }

    // ------------------------------------------------------------------ username

    @Override
    @Transactional(readOnly = true)
    public Map<String, UUID> findIdsByUsernames(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return Map.of();
        }
        List<String> lower = usernames.stream().map(n -> n.toLowerCase(Locale.ROOT)).distinct().toList();
        Map<String, UUID> out = new HashMap<>();
        userRepository.findByUsernamesLower(lower)
                .forEach(u -> out.put(u.getUsername().toLowerCase(Locale.ROOT), u.getId()));
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findIdByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return userRepository.findByUsernameIgnoreCase(username.trim()).map(User::getId);
    }

    /** Dùng trong test */
    Set<UUID> cachedVerified() {
        return verified.stream().collect(Collectors.toSet());
    }
}
