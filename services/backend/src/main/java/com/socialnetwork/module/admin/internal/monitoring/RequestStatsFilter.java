package com.socialnetwork.module.admin.internal.monitoring;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.UUID;

/**
 * Đo thời gian mọi request API (bọc ngoài cùng, tính cả phần bảo mật và rate limit).
 * Ghi theo mẫu đường dẫn ("/api/posts/{id}") để gom nhóm, không ghi query string.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RequestStatsFilter extends OncePerRequestFilter {

    static final String USER_ATTR = RequestStatsFilter.class.getName() + ".userId";

    private final MetricsRecorder recorder;

    public RequestStatsFilter(MetricsRecorder recorder) {
        this.recorder = recorder;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return "OPTIONS".equals(request.getMethod())
                || !uri.startsWith("/api/")
                || uri.startsWith("/api/health"); // cron giữ backend thức, không tính
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        int status = 500;
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String route = pattern != null ? pattern.toString() : status == 404 ? "(không có route)" : "(khác)";
            Object user = request.getAttribute(USER_ATTR);
            recorder.record(request.getMethod(), MetricsRecorder.cut(route, 200), request.getRequestURI(), status, ms,
                    user instanceof UUID id ? id : null);
        }
    }
}
