package com.socialnetwork.module.auth.internal.controller;

import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.config.CookieProperties;
import com.socialnetwork.module.auth.internal.dto.request.LoginRequest;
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
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String ACCESS_TOKEN_COOKIE = "access_token";

    private final AuthService authService;
    private final CookieProperties cookieProperties;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(
                    value = "X-Client-Type",
                    defaultValue = "WEB"
            ) String clientType,
            HttpServletResponse response
    ) {

        AuthResult result = authService.login(request);

        LoginResponse.LoginResponseBuilder builder =
                LoginResponse.builder()
                        .userId(result.getUserId())
                        .username(result.getUsername());

        // ==========================================
        // WEB → HttpOnly Cookie
        // ==========================================

        if ("WEB".equalsIgnoreCase(clientType)) {

            ResponseCookie cookie =
                    accessTokenCookie(result.getAccessToken(), Duration.ofDays(1));

            response.addHeader(
                    HttpHeaders.SET_COOKIE,
                    cookie.toString()
            );
        }

        // ==========================================
        // MOBILE → accessToken
        // ==========================================

        if ("MOBILE".equalsIgnoreCase(clientType)) {
            builder.accessToken(result.getAccessToken());
        }

        return ApiResponse.success(
                "Đăng nhập thành công",
                builder.build()
        );
    }


    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            HttpServletResponse response
    ) {
        ResponseCookie cookie = accessTokenCookie("", Duration.ZERO);

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );

        return ResponseEntity.ok(
                ApiResponse.success("Đăng xuất thành công", null)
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

    private ResponseCookie accessTokenCookie(String value, Duration maxAge) {
        return ResponseCookie
                .from(ACCESS_TOKEN_COOKIE, value)
                .httpOnly(true)
                .secure(cookieProperties.isSecure())
                .sameSite(cookieProperties.getSameSite())
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}