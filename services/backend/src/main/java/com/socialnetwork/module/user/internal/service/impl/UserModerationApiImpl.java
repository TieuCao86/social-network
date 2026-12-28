package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.user.api.UserModerationApi;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.api.event.UserBanned;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserModerationApiImpl implements UserModerationApi {

    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public void ban(UUID userId, Instant until, String reason) {
        User u = require(userId);
        u.setStatus(UserStatus.BANNED);
        u.setBannedUntil(until);
        u.setBanReason(reason == null || reason.isBlank() ? null : reason.strip());
        userRepository.save(u);
        events.publishEvent(new UserBanned(userId, until));
    }

    @Override
    @Transactional
    public void unban(UUID userId) {
        User u = require(userId);
        if (u.getStatus() == UserStatus.BANNED) {
            u.setStatus(UserStatus.ACTIVE);
        }
        u.setBannedUntil(null);
        u.setBanReason(null);
        userRepository.save(u);
    }

    @Override
    @Transactional
    public void changeRole(UUID userId, UserRole role) {
        User u = require(userId);
        u.setRole(role);
        userRepository.save(u);
    }

    @Override
    @Transactional(readOnly = true)
    public UserRole roleOf(UUID userId) {
        return require(userId).getRole();
    }

    private User require(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }
}
