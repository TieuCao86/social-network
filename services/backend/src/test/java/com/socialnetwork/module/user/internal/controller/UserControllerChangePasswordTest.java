package com.socialnetwork.module.user.internal.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.dto.request.ChangePasswordRequest;
import com.socialnetwork.module.user.internal.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** PUT /api/users/me/password */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerChangePasswordTest {

    private static final String URL = "/api/users/me/password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    private UUID userId;
    private UsernamePasswordAuthenticationToken auth;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        CustomUserDetails principal = new CustomUserDetails(userId, "bao", UserRole.USER, UserStatus.ACTIVE);
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private String body(String current, String next, String confirm) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "currentPassword", current,
                "newPassword", next,
                "confirmPassword", confirm));
    }

    @Test
    @DisplayName("Thành công - 200 và gọi service với userId của người đăng nhập")
    void success() throws Exception {
        mockMvc.perform(put(URL)
                        .with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("OldPass123!", "NewPass456!", "NewPass456!")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<ChangePasswordRequest> captor = ArgumentCaptor.forClass(ChangePasswordRequest.class);
        verify(userService).changePassword(eq(userId), captor.capture());
        assertEquals("OldPass123!", captor.getValue().getCurrentPassword());
        assertEquals("NewPass456!", captor.getValue().getNewPassword());
        assertEquals("NewPass456!", captor.getValue().getConfirmPassword());
    }

    @Test
    @DisplayName("Chưa đăng nhập - 401")
    void anonymous_401() throws Exception {
        mockMvc.perform(put(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("OldPass123!", "NewPass456!", "NewPass456!")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Mật khẩu mới dưới 8 ký tự - 400")
    void newPasswordTooShort_400() throws Exception {
        mockMvc.perform(put(URL)
                        .with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("OldPass123!", "short", "short")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Thiếu mật khẩu hiện tại - 400")
    void missingCurrentPassword_400() throws Exception {
        mockMvc.perform(put(URL)
                        .with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newPassword", "NewPass456!",
                                "confirmPassword", "NewPass456!"))))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("Sai mật khẩu hiện tại - 400 PASSWORD_001")
    void wrongCurrentPassword_400() throws Exception {
        doThrow(new BusinessException(ErrorCode.PASSWORD_INCORRECT))
                .when(userService).changePassword(eq(userId), any());

        mockMvc.perform(put(URL)
                        .with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("wrong", "NewPass456!", "NewPass456!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_001"));
    }

    @Test
    @DisplayName("Xác nhận không khớp - 400 PASSWORD_002")
    void confirmationMismatch_400() throws Exception {
        doThrow(new BusinessException(ErrorCode.PASSWORD_CONFIRMATION_FAILED))
                .when(userService).changePassword(eq(userId), any());

        mockMvc.perform(put(URL)
                        .with(authentication(auth))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("OldPass123!", "NewPass456!", "Other4567!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_002"));
    }
}
