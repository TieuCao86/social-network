package com.socialnetwork.module.auth.internal.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.module.auth.internal.entity.RefreshToken;
import com.socialnetwork.module.auth.internal.repository.RefreshTokenRepository;
import com.socialnetwork.module.user.api.UserStatus;
import com.socialnetwork.module.user.internal.entity.User;
import com.socialnetwork.module.user.internal.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Luồng thật qua HTTP + H2: login → refresh (xoay vòng) → dùng lại token cũ → logout.
 * Kiểm tra cả dữ liệu trong bảng auth.refresh_tokens (lưu hash, hạn 7/30 ngày, thu hồi).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthRefreshFlowIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        userRepository.saveAndFlush(User.builder()
                .username("flow_user")
                .email("flow@example.com")
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .status(UserStatus.ACTIVE)
                .build());
    }

    // =========================================================
    // Helpers
    // =========================================================

    private static String sha256(String raw) throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String loginMobile() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("phoneOrEmail", "flow@example.com", "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return json(result).at("/data/refreshToken").asText();
    }

    private MvcResult refreshMobile(String token) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", token))))
                .andReturn();
    }

    private RefreshToken findByRaw(String raw) throws Exception {
        return refreshTokenRepository.findByTokenHash(sha256(raw)).orElseThrow();
    }

    // =========================================================
    // Tests
    // =========================================================

    @Test
    @DisplayName("Login MOBILE - DB lưu SHA-256 của refresh token, hạn 30 ngày")
    void login_StoresHashedToken_Mobile30Days() throws Exception {
        String raw = loginMobile();

        List<RefreshToken> all = refreshTokenRepository.findAll();
        assertEquals(1, all.size());

        RefreshToken stored = all.get(0);
        assertNotEquals(raw, stored.getTokenHash());
        assertEquals(sha256(raw), stored.getTokenHash());
        assertEquals("MOBILE", stored.getClientType());
        assertNull(stored.getRevokedAt());

        Duration ttl = Duration.between(Instant.now(), stored.getExpiresAt());
        assertTrue(ttl.compareTo(Duration.ofDays(30).minusMinutes(1)) > 0
                && ttl.compareTo(Duration.ofDays(30).plusMinutes(1)) < 0, "TTL ~ 30 ngày: " + ttl);
    }

    @Test
    @DisplayName("Login WEB - cookie refresh_token HttpOnly, path /api/auth, Max-Age ~ 7 ngày")
    void login_Web_RefreshCookie7Days() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("phoneOrEmail", "flow@example.com", "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andReturn();

        String refreshCookie = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith("refresh_token="))
                .findFirst().orElseThrow();

        assertTrue(refreshCookie.contains("HttpOnly"));
        assertTrue(refreshCookie.contains("Path=/api/auth"));
        assertTrue(refreshCookie.contains("Max-Age=6047") || refreshCookie.contains("Max-Age=604800"),
                "Max-Age ~ 604800s: " + refreshCookie);

        RefreshToken stored = refreshTokenRepository.findAll().get(0);
        assertEquals("WEB", stored.getClientType());
    }

    @Test
    @DisplayName("Refresh - cấp token mới cùng family, token cũ bị đánh dấu thu hồi")
    void refresh_RotatesToken() throws Exception {
        String oldRaw = loginMobile();

        MvcResult result = refreshMobile(oldRaw);
        assertEquals(200, result.getResponse().getStatus());

        JsonNode body = json(result);
        String newRaw = body.at("/data/refreshToken").asText();
        assertFalse(newRaw.isBlank());
        assertNotEquals(oldRaw, newRaw);
        assertFalse(body.at("/data/accessToken").asText().isBlank());

        RefreshToken oldToken = findByRaw(oldRaw);
        RefreshToken newToken = findByRaw(newRaw);
        assertNotNull(oldToken.getRevokedAt());
        assertNull(newToken.getRevokedAt());
        assertEquals(oldToken.getFamilyId(), newToken.getFamilyId());
    }

    @Test
    @DisplayName("Dùng lại token cũ sau khi đã xoay - 401 AUTH_005 và token mới cũng bị hủy (cả family)")
    void reuseOldToken_RevokesWholeFamily() throws Exception {
        String oldRaw = loginMobile();
        String newRaw = json(refreshMobile(oldRaw)).at("/data/refreshToken").asText();

        mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", oldRaw))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_005"));

        assertNotNull(findByRaw(newRaw).getRevokedAt());

        mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", newRaw))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Refresh với token không tồn tại - 401 AUTH_004")
    void refresh_UnknownToken_401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", "not-a-real-token"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_004"));
    }

    @Test
    @DisplayName("Refresh không gửi token - 401 AUTH_004")
    void refresh_NoToken_401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_004"));
    }

    @Test
    @DisplayName("Refresh WEB bằng cookie - đặt lại cookie mới")
    void refresh_Web_ByCookie() throws Exception {
        String raw = loginMobile();

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("refresh_token", raw)))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.hasItem(containsString("refresh_token="))))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());

        assertNotNull(findByRaw(raw).getRevokedAt());
    }

    @Test
    @DisplayName("Logout - thu hồi token, refresh sau đó bị 401")
    void logout_ThenRefreshFails() throws Exception {
        String raw = loginMobile();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", raw))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertNotNull(findByRaw(raw).getRevokedAt());

        assertEquals(401, refreshMobile(raw).getResponse().getStatus());
    }

    @Test
    @DisplayName("Logout không có token - vẫn 200")
    void logout_NoToken_Ok() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Logout chỉ hủy thiết bị hiện tại, thiết bị khác vẫn refresh được")
    void logout_OnlyCurrentDevice() throws Exception {
        String phone = loginMobile();
        String tablet = loginMobile();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", phone))))
                .andExpect(status().isOk());

        assertEquals(200, refreshMobile(tablet).getResponse().getStatus());
    }

    @Test
    @DisplayName("Logout-all chưa đăng nhập - 401")
    void logoutAll_Anonymous_401() throws Exception {
        mockMvc.perform(post("/api/auth/logout-all"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Logout-all - mọi thiết bị đều bị thu hồi")
    void logoutAll_RevokesEveryDevice() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .header("X-Client-Type", "MOBILE")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("phoneOrEmail", "flow@example.com", "password", PASSWORD))))
                .andReturn();
        String access = json(login).at("/data/accessToken").asText();
        String phone = json(login).at("/data/refreshToken").asText();
        String tablet = loginMobile();

        mockMvc.perform(post("/api/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk());

        assertNotNull(findByRaw(phone).getRevokedAt());
        assertNotNull(findByRaw(tablet).getRevokedAt());
        assertEquals(401, refreshMobile(tablet).getResponse().getStatus());
    }
}
