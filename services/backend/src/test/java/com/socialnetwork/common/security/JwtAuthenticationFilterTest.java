package com.socialnetwork.common.security;

import com.socialnetwork.module.user.entity.UserRole;
import com.socialnetwork.module.user.entity.UserStatus;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test thuần (không cần Spring context, không có UserRepository):
 * chứng minh filter xác thực chỉ dựa vào claim trong JWT.
 */
class JwtAuthenticationFilterTest {

    private static final String SECRET =
            "9a2f8c4e7b1a5d3f8e6c9b2a4f7e1d3c5b8a0f9e8d7c6b5a4f3e2d1c0b9a8f7e";

    private JwtTokenProvider tokenProvider;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(tokenProvider, "jwtExpirationMs", 60_000L);

        filter = new JwtAuthenticationFilter(tokenProvider);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private String token(UUID id, UserRole role, UserStatus status) {
        return tokenProvider.generateToken(id, "user_" + role, role, status);
    }

    private Authentication run(MockHttpServletRequest request) throws Exception {
        filter.doFilter(
                request,
                new MockHttpServletResponse(),
                new MockFilterChain()
        );
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    @DisplayName("Bearer hợp lệ -> authenticated với userId và role lấy từ claim")
    void bearerToken_Authenticates() throws Exception {
        UUID id = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                "Bearer " + token(id, UserRole.ADMIN, UserStatus.ACTIVE));

        Authentication auth = run(request);

        assertNotNull(auth);
        CustomUserDetails principal = (CustomUserDetails) auth.getPrincipal();
        assertEquals(id, principal.getUserId());
        assertEquals(UserRole.ADMIN, principal.getRole());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    @Test
    @DisplayName("Chỉ có cookie access_token -> vẫn authenticated (web)")
    void cookieToken_Authenticates() throws Exception {
        UUID id = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("access_token",
                token(id, UserRole.USER, UserStatus.ACTIVE)));

        Authentication auth = run(request);

        assertNotNull(auth);
        assertEquals(id, ((CustomUserDetails) auth.getPrincipal()).getUserId());
    }

    @Test
    @DisplayName("Có cả Bearer và cookie -> Bearer được ưu tiên")
    void bearerTakesPriorityOverCookie() throws Exception {
        UUID bearerUser = UUID.randomUUID();
        UUID cookieUser = UUID.randomUUID();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                "Bearer " + token(bearerUser, UserRole.USER, UserStatus.ACTIVE));
        request.setCookies(new Cookie("access_token",
                token(cookieUser, UserRole.USER, UserStatus.ACTIVE)));

        Authentication auth = run(request);

        assertNotNull(auth);
        assertEquals(bearerUser,
                ((CustomUserDetails) auth.getPrincipal()).getUserId());
    }

    @Test
    @DisplayName("Claim status = BANNED -> không authenticated")
    void bannedStatus_NotAuthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer "
                + token(UUID.randomUUID(), UserRole.USER, UserStatus.BANNED));

        assertNull(run(request));
    }

    @Test
    @DisplayName("Token rác hoặc sai chữ ký -> không authenticated")
    void invalidToken_NotAuthenticated() throws Exception {
        MockHttpServletRequest garbage = new MockHttpServletRequest();
        garbage.addHeader("Authorization", "Bearer not-a-jwt");
        assertNull(run(garbage));

        SecurityContextHolder.clearContext();

        String forged = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("role", "ADMIN")
                .claim("status", "ACTIVE")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(
                        "another-secret-another-secret-another-secret!!"
                                .getBytes(StandardCharsets.UTF_8)))
                .compact();

        MockHttpServletRequest forgedRequest = new MockHttpServletRequest();
        forgedRequest.addHeader("Authorization", "Bearer " + forged);
        assertNull(run(forgedRequest));
    }

    @Test
    @DisplayName("Token cũ thiếu claim role/status -> bị từ chối, phải đăng nhập lại")
    void legacyTokenWithoutRoleStatus_NotAuthenticated() throws Exception {
        String legacy = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("username", "old_user")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(
                        SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + legacy);

        assertNull(run(request));
    }
}
