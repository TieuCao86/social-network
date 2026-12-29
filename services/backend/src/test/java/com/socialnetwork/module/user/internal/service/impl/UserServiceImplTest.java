package com.socialnetwork.module.user.internal.service.impl;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import com.socialnetwork.module.user.api.event.UserDeleted;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.entity.UserProfile;
import com.socialnetwork.module.user.internal.entity.UserSetting;
import com.socialnetwork.module.user.internal.mapper.UserMapper;
import com.socialnetwork.module.user.internal.repository.UserProfileRepository;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import com.socialnetwork.module.user.internal.repository.UserSettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import com.socialnetwork.module.user.internal.cache.UserSummaryCache;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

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

    private UserCreateRequest request;
    private UserProfile sampleProfile;

    @BeforeEach
    void setUp() {
        request = new UserCreateRequest();
        request.setUsername("new_user");
        request.setEmail("new@example.com");
        request.setPassword("Password123!");

        sampleProfile = UserProfile.builder()
                .userId(UUID.randomUUID())
                .fullName("Test User")
                .build();
    }

    // =========================================================
    // CREATE USER - SUCCESS
    // =========================================================

    @Test
    @DisplayName("createUser - Tạo User thành công")
    void createUser_Success() {
        UUID userId = UUID.randomUUID();

        User user = User.builder()
                .id(userId)
                .username("new_user")
                .email("new@example.com")
                .passwordHash("encoded_password")
                .build();

        UserResponse expectedResponse = UserResponse.builder()
                .username("new_user")
                .email("new@example.com")
                .build();

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_password");
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        // Truyền đủ 2 tham số (User, UserProfile) - có thể dùng any() hoặc sampleProfile
        when(userMapper.toResponse(any(User.class), nullable(UserProfile.class)))
                .thenReturn(expectedResponse);

        UserResponse result = userService.createUser(request);

        assertNotNull(result);
        assertEquals("new_user", result.getUsername());
        assertEquals("new@example.com", result.getEmail());

        verify(userRepository).existsByUsername("new_user");
        verify(userRepository).existsByEmail("new@example.com");
        verify(passwordEncoder).encode("Password123!");
        verify(userRepository).saveAndFlush(user);
        verify(userProfileRepository).save(any());
        verify(userSettingRepository).save(any());
        verify(userMapper)
                .toResponse(any(User.class), nullable(UserProfile.class));
    }

    // =========================================================
    // CREATE USER - MISSING EMAIL & PHONE
    // =========================================================

    @Test
    @DisplayName("createUser - Thiếu cả Email và Phone")
    void createUser_MissingEmailAndPhone() {
        request.setEmail(null);
        request.setPhone(null);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> userService.createUser(request)
        );

        assertEquals(ErrorCode.EMAIL_OR_PHONE_REQUIRED, exception.getErrorCode());

        verifyNoInteractions(userRepository);
        verifyNoInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userProfileRepository);
        verifyNoInteractions(userSettingRepository);
    }

    // =========================================================
    // CREATE USER - DUPLICATE USERNAME
    // =========================================================

    @Test
    @DisplayName("createUser - Username đã tồn tại")
    void createUser_DuplicateUsername() {
        when(userRepository.existsByUsername("new_user")).thenReturn(true);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> userService.createUser(request)
        );

        assertEquals(ErrorCode.USERNAME_ALREADY_EXISTS, exception.getErrorCode());

        verify(userRepository).existsByUsername("new_user");
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userProfileRepository);
        verifyNoInteractions(userSettingRepository);
    }

    // =========================================================
    // CREATE USER - DUPLICATE EMAIL
    // =========================================================

    @Test
    @DisplayName("createUser - Email đã tồn tại")
    void createUser_DuplicateEmail() {
        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(true);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> userService.createUser(request)
        );

        assertEquals(ErrorCode.EMAIL_ALREADY_EXISTS, exception.getErrorCode());

        verify(userRepository).existsByUsername("new_user");
        verify(userRepository).existsByEmail("new@example.com");
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userProfileRepository);
        verifyNoInteractions(userSettingRepository);
    }

    // =========================================================
    // CREATE USER - DUPLICATE PHONE
    // =========================================================

    @Test
    @DisplayName("createUser - Phone đã tồn tại")
    void createUser_DuplicatePhone() {
        request.setEmail(null);
        request.setPhone("0912345678");

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByPhone("0912345678")).thenReturn(true);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> userService.createUser(request)
        );

        assertEquals(ErrorCode.PHONE_ALREADY_EXISTS, exception.getErrorCode());

        verify(userRepository).existsByUsername("new_user");
        verify(userRepository).existsByPhone("0912345678");
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(userMapper);
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userProfileRepository);
        verifyNoInteractions(userSettingRepository);
    }

    // =========================================================
    // CREATE USER - EMAIL NORMALIZATION
    // =========================================================

    @Test
    @DisplayName("createUser - Chuẩn hóa Email")
    void createUser_NormalizeEmail() {
        request.setEmail("  NEW@EXAMPLE.COM  ");

        User user = User.builder().id(UUID.randomUUID()).build();
        UserResponse response = UserResponse.builder().username("new_user").email("new@example.com").build();

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_password");
        when(userRepository.saveAndFlush(user)).thenReturn(user);
        when(userMapper.toResponse(eq(user), nullable(UserProfile.class)))
                .thenReturn(response);

        UserResponse result = userService.createUser(request);

        assertEquals("new@example.com", user.getEmail());
        assertEquals("new_user", user.getUsername());
        assertEquals("encoded_password", user.getPasswordHash());
        assertEquals("new@example.com", result.getEmail());

        verify(userRepository).existsByEmail("new@example.com");
    }

    // =========================================================
    // CREATE USER - PHONE NORMALIZATION
    // =========================================================

    @Test
    @DisplayName("createUser - Chuẩn hóa Phone")
    void createUser_NormalizePhone() {
        request.setEmail(null);
        request.setPhone("  0912345678  ");

        User user = User.builder().id(UUID.randomUUID()).build();
        UserResponse response = UserResponse.builder().username("new_user").build();

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByPhone("0912345678")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_password");
        when(userRepository.saveAndFlush(user)).thenReturn(user);
        when(userMapper.toResponse(eq(user), nullable(UserProfile.class)))
                .thenReturn(response);

        userService.createUser(request);

        assertEquals("0912345678", user.getPhone());
        verify(userRepository).existsByPhone("0912345678");
    }

    // =========================================================
    // CREATE USER - PASSWORD ENCODE
    // =========================================================

    @Test
    @DisplayName("createUser - Password được mã hóa")
    void createUser_PasswordEncoded() {
        User user = User.builder().id(UUID.randomUUID()).build();
        UserResponse response = UserResponse.builder().username("new_user").build();

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("HASHED_PASSWORD");
        when(userRepository.saveAndFlush(user)).thenReturn(user);
        when(userMapper.toResponse(eq(user), nullable(UserProfile.class)))
                .thenReturn(response);

        userService.createUser(request);

        assertEquals("HASHED_PASSWORD", user.getPasswordHash());
        verify(passwordEncoder).encode("Password123!");
    }

    // =========================================================
    // CREATE USER - EMAIL + PHONE
    // =========================================================

    @Test
    @DisplayName("createUser - Email và Phone đều được cung cấp")
    void createUser_EmailAndPhoneProvided() {
        request.setEmail("new@example.com");
        request.setPhone("0909999999");

        User user = User.builder().id(UUID.randomUUID()).build();
        UserResponse response = UserResponse.builder().username("new_user").email("new@example.com").build();

        when(userRepository.existsByUsername("new_user")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("0909999999")).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_password");
        when(userRepository.saveAndFlush(user)).thenReturn(user);
        when(userMapper.toResponse(eq(user), nullable(UserProfile.class))).thenReturn(response);

        UserResponse result = userService.createUser(request);

        assertNotNull(result);
        verify(userRepository).existsByUsername("new_user");
        verify(userRepository).existsByEmail("new@example.com");
        verify(userRepository).existsByPhone("0909999999");
        verify(userRepository).saveAndFlush(user);
        verify(userProfileRepository).save(any());
        verify(userSettingRepository).save(any());
    }

    // =========================================================
    // GET CURRENT USER PROFILE
    // =========================================================

    @Test
    @DisplayName("getCurrentUserProfile - Lấy thông tin User thành công")
    void getCurrentUserProfile_Success() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(userId)
                .username("test_user")
                .email("test@example.com")
                .build();

        UserResponse expectedResponse = UserResponse.builder()
                .username("test_user")
                .email("test@example.com")
                .build();

        // Mock cả userRepository lẫn userProfileRepository (nếu service gọi cả 2 để lấy profile)
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userProfileRepository.findById(userId)).thenReturn(Optional.of(sampleProfile));

        // Mock toResponse với đủ 2 tham số
        when(userMapper.toResponse(user, sampleProfile)).thenReturn(expectedResponse);

        UserResponse result = userService.getCurrentUserProfile(userId);

        assertNotNull(result);
        assertEquals("test_user", result.getUsername());
        assertEquals("test@example.com", result.getEmail());

        verify(userRepository).findById(userId);
        verify(userProfileRepository).findById(userId);
        verify(userMapper).toResponse(user, sampleProfile);
    }

    @Test
    @DisplayName("getCurrentUserProfile - Ném exception khi không tìm thấy User")
    void getCurrentUserProfile_NotFound_ThrowsException() {
        UUID userId = UUID.randomUUID();

        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(
                BusinessException.class,
                () -> userService.getCurrentUserProfile(userId)
        );

        verify(userRepository).findById(userId);
        verifyNoInteractions(userMapper);
    }

    // =========================================================
    // DELETE ACCOUNT
    // =========================================================

    @Test
    @DisplayName("deleteAccount - Xoá profile, setting, user rồi phát UserDeleted")
    void deleteAccount_Success() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).username("bye").build();
        UserProfile profile = UserProfile.builder().userId(userId).build();
        UserSetting setting = UserSetting.builder().userId(userId).build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userProfileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(userSettingRepository.findById(userId)).thenReturn(Optional.of(setting));

        userService.deleteAccount(userId);

        // Xoá bảng con trước, user sau; event phát cuối cùng
        InOrder order = inOrder(userProfileRepository, userSettingRepository, userRepository, eventPublisher);
        order.verify(userProfileRepository).delete(profile);
        order.verify(userSettingRepository).delete(setting);
        order.verify(userRepository).delete(user);

        ArgumentCaptor<UserDeleted> event = ArgumentCaptor.forClass(UserDeleted.class);
        order.verify(eventPublisher).publishEvent(event.capture());
        assertEquals(userId, event.getValue().userId());
    }

    @Test
    @DisplayName("deleteAccount - User không tồn tại: USER_NOT_FOUND, không phát event")
    void deleteAccount_NotFound() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> userService.deleteAccount(userId)
        );

        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(eventPublisher);
    }
}
