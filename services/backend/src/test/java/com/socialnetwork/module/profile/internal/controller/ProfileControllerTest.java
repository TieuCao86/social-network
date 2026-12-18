package com.socialnetwork.module.profile.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.profile.internal.dto.ProfileResponse;
import com.socialnetwork.module.profile.internal.service.ProfileService;
import com.socialnetwork.module.relationship.api.RelationshipStatus;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProfileService profileService;

    private UUID me;
    private UsernamePasswordAuthenticationToken auth;

    @BeforeEach
    void setUp() {
        me = UUID.randomUUID();
        CustomUserDetails principal = new CustomUserDetails(me, "bao", UserRole.USER, UserStatus.ACTIVE);
        auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("GET /api/profiles/me - 1 lần gọi trả đủ avatar, cover và các số đếm")
    void getMyProfile_ReturnsAllFields() throws Exception {
        when(profileService.getProfile(me, me)).thenReturn(ProfileResponse.builder()
                .userId(me)
                .username("bao")
                .fullName("Nguyễn Bảo")
                .avatarUrl("/api/files/avatar")
                .coverUrl("/api/files/cover")
                .birthDate(LocalDate.of(2004, 5, 20))
                .friendCount(12)
                .followerCount(34)
                .followingCount(5)
                .postCount(8)
                .self(true)
                .build());

        mockMvc.perform(get("/api/profiles/me").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(me.toString()))
                .andExpect(jsonPath("$.data.avatarUrl").value("/api/files/avatar"))
                .andExpect(jsonPath("$.data.coverUrl").value("/api/files/cover"))
                .andExpect(jsonPath("$.data.friendCount").value(12))
                .andExpect(jsonPath("$.data.followerCount").value(34))
                .andExpect(jsonPath("$.data.followingCount").value(5))
                .andExpect(jsonPath("$.data.postCount").value(8))
                .andExpect(jsonPath("$.data.self").value(true))
                .andExpect(jsonPath("$.data.birthDate").value("2004-05-20"))
                .andExpect(jsonPath("$.data.relationshipStatus").doesNotExist());

        verify(profileService).getProfile(me, me);
    }

    @Test
    @DisplayName("GET /api/profiles/{userId} - hồ sơ người khác có relationshipStatus, không có birthDate")
    void getOtherProfile() throws Exception {
        UUID other = UUID.randomUUID();
        when(profileService.getProfile(me, other)).thenReturn(ProfileResponse.builder()
                .userId(other)
                .username("lan")
                .friendCount(0)
                .followerCount(1)
                .followingCount(2)
                .postCount(3)
                .self(false)
                .relationshipStatus(RelationshipStatus.REQUEST_SENT)
                .build());

        mockMvc.perform(get("/api/profiles/{id}", other).with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.self").value(false))
                .andExpect(jsonPath("$.data.relationshipStatus").value("REQUEST_SENT"))
                .andExpect(jsonPath("$.data.birthDate").doesNotExist())
                // Số đếm = 0 vẫn phải có trong JSON (long nguyên thủy, không bị NON_NULL bỏ đi)
                .andExpect(jsonPath("$.data.friendCount").value(0))
                .andExpect(jsonPath("$.data.postCount").value(3));

        verify(profileService).getProfile(me, other);
    }

    @Test
    @DisplayName("GET /api/profiles/{userId} - bị chặn / không tồn tại trả 404")
    void getProfile_NotFound() throws Exception {
        UUID other = UUID.randomUUID();
        when(profileService.getProfile(me, other))
                .thenThrow(new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        mockMvc.perform(get("/api/profiles/{id}", other).with(authentication(auth)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("COMMON_004"));
    }

    @Test
    @DisplayName("GET /api/profiles/me - chưa đăng nhập trả 401")
    void getMyProfile_Anonymous_401() throws Exception {
        mockMvc.perform(get("/api/profiles/me"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(profileService);
    }
}
