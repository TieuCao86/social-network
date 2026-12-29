package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.api.event.UserPasswordChanged;
import com.socialnetwork.module.user.internal.dto.request.ChangePasswordRequest;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.mapper.UserMapper;
import com.socialnetwork.module.user.internal.repository.UserProfileRepository;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.repository.UserSettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** UserServiceImpl.changePassword - PUT /api/users/me/password. */
@ExtendWith(MockitoExtension.class)
class UserServiceImplChangePasswordTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private UserSettingRepository userSettingRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private UserSummaryCache summaryCache;

    @InjectMocks
    private UserServiceImpl userService;

    private UUID userId;
    private User user;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = User.builder()
                .id(userId)
                .username("bao")
                .email("bao@example.com")
                .passwordHash("old-hash")
                .status(UserStatus.ACTIVE)
                .build();
    }

    private static ChangePasswordRequest request(String current, String next, String confirm) {
        return ChangePasswordRequest.builder()
                .currentPassword(current)
                .newPassword(next)
                .confirmPassword(confirm)
                .build();
    }

    @Test
    @DisplayName("Thành công - lưu hash mới rồi phát UserPasswordChanged")
    void success_SavesHashAndPublishesEvent() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass123!", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("NewPass456!", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("NewPass456!")).thenReturn("new-hash");

        userService.changePassword(userId, request("OldPass123!", "NewPass456!", "NewPass456!"));

        assertEquals("new-hash", user.getPasswordHash());

        InOrder order = inOrder(userRepository, eventPublisher);
        order.verify(userRepository).save(user);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        order.verify(eventPublisher).publishEvent(event.capture());
        UserPasswordChanged changed = assertInstanceOf(UserPasswordChanged.class, event.getValue());
        assertEquals(userId, changed.userId());
        assertNotNull(changed.occurredAt());
    }

    @Test
    @DisplayName("Sai mật khẩu hiện tại - PASSWORD_INCORRECT, không lưu, không phát event")
    void wrongCurrentPassword() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(userId, request("wrong", "NewPass456!", "NewPass456!")));

        assertEquals(ErrorCode.PASSWORD_INCORRECT, ex.getErrorCode());
        assertEquals("old-hash", user.getPasswordHash());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Xác nhận không khớp - PASSWORD_CONFIRMATION_FAILED, không chạm DB")
    void confirmationMismatch() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(userId, request("OldPass123!", "NewPass456!", "Different!")));

        assertEquals(ErrorCode.PASSWORD_CONFIRMATION_FAILED, ex.getErrorCode());
        verifyNoInteractions(userRepository, passwordEncoder, eventPublisher);
    }

    @Test
    @DisplayName("Mật khẩu mới trùng mật khẩu cũ - PASSWORD_SAME_AS_OLD")
    void sameAsOld() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass123!", "old-hash")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(userId, request("OldPass123!", "OldPass123!", "OldPass123!")));

        assertEquals(ErrorCode.PASSWORD_SAME_AS_OLD, ex.getErrorCode());
        verify(userRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("User không tồn tại - USER_NOT_FOUND")
    void userNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.changePassword(userId, request("OldPass123!", "NewPass456!", "NewPass456!")));

        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
        verifyNoInteractions(passwordEncoder, eventPublisher);
    }
}
