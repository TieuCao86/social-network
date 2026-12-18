package com.socialnetwork.module.auth.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.config.CookieProperties;
import com.socialnetwork.module.auth.internal.dto.request.RefreshRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.auth.internal.dto.response.LoginResponse;
import com.socialnetwork.module.auth.internal.service.AuthService;
import com.socialnetwork.module.user.api.UserRole;
import com.socialnetwork.module.user.api.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** POST /api/auth/refresh, /logout, /logout-all (unit test controller, không dựng Spring context). */
@ExtendWith(MockitoExtension.class)
class AuthControllerRefreshLogoutTest {

    @Mock
    private AuthService authService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private AuthController controller;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        CookieProperties properties = new CookieProperties();
        properties.setSecure(true);
        properties.setSameSite("Lax");

        controller = new AuthController(authService, properties, jwtTokenProvider);
        response = new MockHttpServletResponse();
    }

    private AuthResult rotated(Duration refreshTtl) {
        return AuthResult.builder()
                .userId(UUID.randomUUID())
                .username("user")
                .accessToken("new-access")
                .refreshToken("new-refresh")
                .refreshExpiresAt(Instant.now().plus(refreshTtl))
                .build();
    }

    private static RefreshRequest body(String token) {
        RefreshRequest r = new RefreshRequest();
        r.setRefreshToken(token);
        return r;
    }

    private List<String> setCookies() {
        return response.getHeaders(HttpHeaders.SET_COOKIE);
    }

    private String cookieNamed(String name) {
        return setCookies().stream()
                .filter(c -> c.startsWith(name + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Không có cookie " + name + " trong " + setCookies()));
    }

    /** Lấy Max-Age (giây) từ header Set-Cookie. */
    private static long maxAge(String setCookie) {
        for (String part : setCookie.split(";")) {
            String p = part.trim();
            if (p.startsWith("Max-Age=")) {
                return Long.parseLong(p.substring("Max-Age=".length()));
            }
        }
        throw new AssertionError("Thiếu Max-Age: " + setCookie);
    }

    // =========================================================
    // REFRESH
    // =========================================================

    @Nested
    @DisplayName("POST /api/auth/refresh")
    class RefreshTests {

        @Test
        @DisplayName("WEB - đọc token từ cookie, đặt lại cookie access (15 phút) và refresh (7 ngày, path /api/auth)")
        void web_FromCookie_RewritesCookies() {
            when(authService.refresh("cookie-token")).thenReturn(rotated(Duration.ofDays(7)));
            when(jwtTokenProvider.getAccessTokenTtl()).thenReturn(Duration.ofMinutes(15));

            ApiResponse<LoginResponse> result = controller.refresh("WEB", "cookie-token", null, response);

            verify(authService).refresh("cookie-token");

            String access = cookieNamed("access_token");
            assertTrue(access.contains("access_token=new-access"));
            assertTrue(access.contains("Path=/;") || access.endsWith("Path=/"));
            assertTrue(access.contains("HttpOnly"));
            assertEquals(15 * 60, maxAge(access));

            String refresh = cookieNamed("refresh_token");
            assertTrue(refresh.contains("refresh_token=new-refresh"));
            assertTrue(refresh.contains("Path=/api/auth"));
            assertTrue(refresh.contains("HttpOnly"));
            assertTrue(refresh.contains("Secure"));
            long sevenDays = Duration.ofDays(7).toSeconds();
            assertTrue(Math.abs(maxAge(refresh) - sevenDays) <= 5, "Max-Age refresh ~ 7 ngày");

            // WEB không lộ token trong body
            assertNull(result.getData().getAccessToken());
            assertNull(result.getData().getRefreshToken());
            assertEquals("user", result.getData().getUsername());
        }

        @Test
        @DisplayName("Có cả cookie và body - ưu tiên cookie")
        void cookieTakesPriorityOverBody() {
            when(authService.refresh("cookie-token")).thenReturn(rotated(Duration.ofDays(7)));
            when(jwtTokenProvider.getAccessTokenTtl()).thenReturn(Duration.ofMinutes(15));

            controller.refresh("WEB", "cookie-token", body("body-token"), response);

            verify(authService).refresh("cookie-token");
            verify(authService, never()).refresh("body-token");
        }

        @Test
        @DisplayName("Cookie rỗng - dùng token trong body")
        void blankCookie_FallsBackToBody() {
            when(authService.refresh("body-token")).thenReturn(rotated(Duration.ofDays(30)));

            controller.refresh("MOBILE", "  ", body("body-token"), response);

            verify(authService).refresh("body-token");
        }

        @Test
        @DisplayName("MOBILE - đọc token từ body, trả token mới trong body, không đặt cookie")
        void mobile_FromBody_ReturnsTokensInBody() {
            when(authService.refresh("body-token")).thenReturn(rotated(Duration.ofDays(30)));

            ApiResponse<LoginResponse> result = controller.refresh("MOBILE", null, body("body-token"), response);

            assertEquals("new-access", result.getData().getAccessToken());
            assertEquals("new-refresh", result.getData().getRefreshToken());
            assertTrue(setCookies().isEmpty());
            verifyNoInteractions(jwtTokenProvider);
        }

        @Test
        @DisplayName("Không có token - service nhận null (sẽ ném REFRESH_TOKEN_INVALID)")
        void noToken_PassesNull() {
            when(authService.refresh(null)).thenThrow(new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> controller.refresh("WEB", null, null, response));

            assertEquals(ErrorCode.REFRESH_TOKEN_INVALID, ex.getErrorCode());
            assertTrue(setCookies().isEmpty());
        }

        @Test
        @DisplayName("Token bị thu hồi - ném lỗi, không đặt cookie mới")
        void revoked_NoCookies() {
            when(authService.refresh("old")).thenThrow(new BusinessException(ErrorCode.REFRESH_TOKEN_REVOKED));

            BusinessException ex = assertThrows(BusinessException.class,
                    () -> controller.refresh("WEB", "old", null, response));

            assertEquals(ErrorCode.REFRESH_TOKEN_REVOKED, ex.getErrorCode());
            assertTrue(setCookies().isEmpty());
        }
    }

    // =========================================================
    // LOGOUT
    // =========================================================

    @Nested
    @DisplayName("POST /api/auth/logout")
    class LogoutTests {

        @Test
        @DisplayName("WEB - thu hồi token trong cookie và xóa 2 cookie (Max-Age=0, đúng path)")
        void web_RevokesAndClearsCookies() {
            var result = controller.logout("cookie-token", null, response);

            verify(authService).logout("cookie-token");
            assertEquals(200, result.getStatusCode().value());

            String access = cookieNamed("access_token");
            String refresh = cookieNamed("refresh_token");
            assertEquals(0, maxAge(access));
            assertEquals(0, maxAge(refresh));
            assertTrue(refresh.contains("Path=/api/auth"));
        }

        @Test
        @DisplayName("MOBILE - thu hồi token gửi trong body")
        void mobile_RevokesBodyToken() {
            controller.logout(null, body("body-token"), response);

            verify(authService).logout("body-token");
        }

        @Test
        @DisplayName("Không có token - vẫn trả 200 để client luôn thoát được")
        void noToken_StillOk() {
            var result = controller.logout(null, null, response);

            verify(authService).logout(null);
            assertEquals(200, result.getStatusCode().value());
            assertTrue(result.getBody().isSuccess());
        }
    }

    // =========================================================
    // LOGOUT ALL
    // =========================================================

    @Nested
    @DisplayName("POST /api/auth/logout-all")
    class LogoutAllTests {

        @Test
        @DisplayName("Đã đăng nhập - thu hồi mọi token của user và xóa cookie")
        void authenticated_RevokesAll() {
            UUID userId = UUID.randomUUID();
            CustomUserDetails principal = new CustomUserDetails(userId, "user", UserRole.USER, UserStatus.ACTIVE);

            var result = controller.logoutAll(principal, response);

            verify(authService).logoutAll(userId);
            assertEquals(200, result.getStatusCode().value());
            assertEquals(0, maxAge(cookieNamed("refresh_token")));
        }

        @Test
        @DisplayName("Chưa đăng nhập - UNAUTHORIZED, không gọi service")
        void anonymous_Unauthorized() {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> controller.logoutAll(null, response));

            assertEquals(ErrorCode.UNAUTHORIZED, ex.getErrorCode());
            verify(authService, never()).logoutAll(any());
            assertTrue(setCookies().isEmpty());
        }
    }
}
