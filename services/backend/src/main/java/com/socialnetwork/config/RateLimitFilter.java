package com.socialnetwork.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.ratelimit.RateLimiter;
import com.socialnetwork.common.response.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * Giới hạn số lần gọi các API xác thực theo IP, chống dò mật khẩu và tạo tài khoản hàng loạt.
 * IP lấy từ getRemoteAddr(): ở prod đã bật forward-headers-strategy nên là IP thật của người dùng.
 * Tắt bằng app.rate-limit.enabled=false (profile test).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.rate-limit.enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(int limit, Duration window) {
    }

    /** Chỉ áp cho POST tới đúng các đường dẫn này */
    private static final Map<String, Rule> RULES = Map.of(
            "/api/auth/login", new Rule(10, Duration.ofMinutes(1)),
            "/api/auth/register", new Rule(5, Duration.ofHours(1)),
            "/api/auth/forgot-password", new Rule(5, Duration.ofMinutes(15)),
            "/api/auth/reset-password", new Rule(10, Duration.ofMinutes(15)),
            "/api/auth/refresh", new Rule(60, Duration.ofMinutes(1))
    );

    private final RateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod()) || !RULES.containsKey(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        Rule rule = RULES.get(path);
        long waitSeconds = rateLimiter.hit("ip:" + path + ":" + request.getRemoteAddr(), rule.limit(), rule.window());

        if (waitSeconds > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(waitSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), ApiResponse.error(ErrorCode.TOO_MANY_REQUESTS));
            return;
        }
        chain.doFilter(request, response);
    }
}