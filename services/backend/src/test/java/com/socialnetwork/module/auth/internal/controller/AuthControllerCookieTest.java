
package com.socialnetwork.module.auth.internal.controller;

import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.config.CookieProperties;
import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.auth.internal.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;
import java.util.UUID;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerCookieTest {

    @Mock
    private AuthService authService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private AuthController controller(boolean secure) {
        CookieProperties properties = new CookieProperties();
        properties.setSecure(secure);
        properties.setSameSite("Lax");

        return new AuthController(authService, properties, jwtTokenProvider);
    }

    private void stubLogin() {
        when(authService.login(any(LoginRequest.class), eq("WEB")))
                .thenReturn(
                        AuthResult.builder()
                                .userId(UUID.randomUUID())
                                .username("user")
                                .accessToken("jwt-token")
                                .refreshToken("refresh-token")
                                .refreshExpiresAt(Instant.now().plus(Duration.ofDays(7)))
                                .build()
                );

        when(jwtTokenProvider.getAccessTokenTtl())
                .thenReturn(Duration.ofMinutes(15));
    }

    @Test
    @DisplayName("login WEB - secure=true -> cookie có Secure, HttpOnly, SameSite=Lax")
    void login_Web_SecureTrue() {
        stubLogin();

        MockHttpServletResponse response = new MockHttpServletResponse();

        controller(true).login(new LoginRequest(), "WEB", response);

        String cookie = response.getHeader("Set-Cookie");

        assertNotNull(cookie);
        assertTrue(cookie.contains("access_token=jwt-token"));
        assertTrue(cookie.contains("; Secure"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
    }

    @Test
    @DisplayName("login WEB - secure=false -> cookie không có Secure")
    void login_Web_SecureFalse() {
        stubLogin();

        MockHttpServletResponse response = new MockHttpServletResponse();

        controller(false).login(new LoginRequest(), "WEB", response);

        String cookie = response.getHeader("Set-Cookie");

        assertNotNull(cookie);
        assertFalse(cookie.contains("; Secure"));
        assertTrue(cookie.contains("HttpOnly"));
    }

    @Test
    @DisplayName("logout - cookie xóa token mang đúng cờ Secure")
    void logout_UsesSameSecureFlag() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller(true).logout(null, null, response);

        String cookie = response.getHeader("Set-Cookie");

        assertNotNull(cookie);
        assertTrue(cookie.contains("Max-Age=0"));
        assertTrue(cookie.contains("; Secure"));
    }

    @Test
    @DisplayName("login MOBILE - không đặt cookie")
    void login_Mobile_NoCookie() {
        when(authService.login(any(LoginRequest.class), eq("MOBILE")))
                .thenReturn(
                        AuthResult.builder()
                                .userId(UUID.randomUUID())
                                .username("user")
                                .accessToken("jwt-token")
                                .refreshToken("refresh-token")
                                .refreshExpiresAt(Instant.now().plus(Duration.ofDays(30)))
                                .build()
                );

        MockHttpServletResponse response = new MockHttpServletResponse();

        controller(true).login(new LoginRequest(), "MOBILE", response);

        assertNull(response.getHeader("Set-Cookie"));
    }
}
