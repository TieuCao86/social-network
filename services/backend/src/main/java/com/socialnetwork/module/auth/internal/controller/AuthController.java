package com.socialnetwork.module.auth.internal.controller;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.common.security.JwtTokenProvider;
import com.socialnetwork.config.CookieProperties;
import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
import com.socialnetwork.module.auth.internal.dto.request.RefreshRequest;
import com.socialnetwork.module.auth.internal.dto.response.AuthResult;
import com.socialnetwork.module.auth.internal.dto.response.LoginResponse;
import com.socialnetwork.module.auth.internal.service.AuthService;
import com.socialnetwork.module.user.api.dto.UserCreateRequest;
import com.socialnetwork.module.user.api.dto.UserResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String ACCESS_TOKEN_COOKIE = "access_token";
    private static final String REFRESH_TOKEN_COOKIE = "refresh_token";

    /** Cookie refresh chỉ được trình duyệt gửi tới /api/auth/*, không gửi kèm mọi request API. */
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final AuthService authService;
    private final CookieProperties cookieProperties;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Client-Type", defaultValue = "WEB") String clientType,
            HttpServletResponse response
    ) {
        AuthResult result = authService.login(request, clientType);

        return ApiResponse.success(
                "Đăng nhập thành công",
                writeTokens(result, clientType, response)
        );
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(
            @RequestHeader(value = "X-Client-Type", defaultValue = "WEB") String clientType,
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String cookieToken,
            @RequestBody(required = false) RefreshRequest body,
            HttpServletResponse response
    ) {
        AuthResult result = authService.refresh(resolveRefreshToken(cookieToken, body));

        return ApiResponse.success(
                "Làm mới token thành công",
                writeTokens(result, clientType, response)
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String cookieToken,
            @RequestBody(required = false) RefreshRequest body,
            HttpServletResponse response
    ) {
        // Luôn thành công, kể cả khi token thiếu hoặc sai, để client luôn thoát được
        authService.logout(resolveRefreshToken(cookieToken, body));
        clearAuthCookies(response);

        return ResponseEntity.ok(
                ApiResponse.success("Đăng xuất thành công", null)
        );
    }

    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletResponse response
    ) {
        if (userDetails == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        authService.logoutAll(userDetails.getUserId());
        clearAuthCookies(response);

        return ResponseEntity.ok(
                ApiResponse.success("Đã đăng xuất khỏi mọi thiết bị", null)
        );
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> register(
            @Valid @RequestBody UserCreateRequest request
    ) {
        UserResponse response = authService.register(request);

        return ApiResponse.success(
                "Đăng ký tài khoản thành công",
                response
        );
    }

    // ==========================================
    // Helpers
    // ==========================================

    /** WEB → cookie HttpOnly; MOBILE → trả trong body. Giá trị lạ coi như WEB. */
    private LoginResponse writeTokens(
            AuthResult result,
            String clientType,
            HttpServletResponse response
    ) {
        LoginResponse.LoginResponseBuilder body = LoginResponse.builder()
                .userId(result.getUserId())
                .username(result.getUsername());

        if ("MOBILE".equalsIgnoreCase(clientType)) {
            body.accessToken(result.getAccessToken())
                    .refreshToken(result.getRefreshToken());
        } else {
            response.addHeader(HttpHeaders.SET_COOKIE,
                    cookie(ACCESS_TOKEN_COOKIE, result.getAccessToken(), "/",
                            jwtTokenProvider.getAccessTokenTtl()).toString());

            response.addHeader(HttpHeaders.SET_COOKIE,
                    cookie(REFRESH_TOKEN_COOKIE, result.getRefreshToken(), REFRESH_COOKIE_PATH,
                            Duration.between(Instant.now(), result.getRefreshExpiresAt())).toString());
        }

        return body.build();
    }

    private void clearAuthCookies(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookie(ACCESS_TOKEN_COOKIE, "", "/", Duration.ZERO).toString());

        // Path phải giống lúc set thì trình duyệt mới xóa được
        response.addHeader(HttpHeaders.SET_COOKIE,
                cookie(REFRESH_TOKEN_COOKIE, "", REFRESH_COOKIE_PATH, Duration.ZERO).toString());
    }

    private String resolveRefreshToken(String cookieToken, RefreshRequest body) {
        if (cookieToken != null && !cookieToken.isBlank()) {
            return cookieToken;
        }
        return body != null ? body.getRefreshToken() : null;
    }

    private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie
                .from(name, value)
                .httpOnly(true)
                .secure(cookieProperties.isSecure())
                .sameSite(cookieProperties.getSameSite())
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}