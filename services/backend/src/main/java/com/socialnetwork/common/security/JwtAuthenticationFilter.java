package com.socialnetwork.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String ACCESS_TOKEN_COOKIE = "access_token";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        try {
            String token = resolveToken(request);

            if (token != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

                // Parse một lần, lấy userId/role/status từ claim, không query DB
                JwtPayload payload = jwtTokenProvider.parseToken(token);
                CustomUserDetails userDetails = CustomUserDetails.from(payload);

                // Chỉ lập authentication khi tài khoản đang ACTIVE (theo claim)
                if (userDetails.isEnabled()) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );

                    SecurityContextHolder
                            .getContext()
                            .setAuthentication(authentication);
                }
            }

        } catch (Exception ex) {
            log.debug("JWT không hợp lệ: {}", ex.getMessage());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Thứ tự ưu tiên lấy JWT:
     * 1. Header "Authorization: Bearer <token>" (mobile / API client)
     * 2. Cookie HttpOnly "access_token" (web)
     */
    private String resolveToken(HttpServletRequest request) {
        String bearerToken = getTokenFromAuthorizationHeader(request);
        if (bearerToken != null) {
            return bearerToken;
        }
        return getTokenFromCookie(request);
    }

    private String getTokenFromAuthorizationHeader(
            HttpServletRequest request
    ) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header == null
                || !header.regionMatches(
                true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private String getTokenFromCookie(
            HttpServletRequest request
    ) {

        Cookie[] cookies = request.getCookies();

        if (cookies == null) {
            return null;
        }

        for (Cookie cookie : cookies) {
            if (ACCESS_TOKEN_COOKIE.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }

        return null;
    }
}
