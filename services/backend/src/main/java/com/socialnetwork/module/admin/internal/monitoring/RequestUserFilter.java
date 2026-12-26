package com.socialnetwork.module.admin.internal.monitoring;

import com.socialnetwork.common.security.CustomUserDetails;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Chạy sau Spring Security: ghi userId vào request để {@link RequestStatsFilter} (bọc ngoài)
 * đếm người dùng hoạt động. Sau khi Security chạy xong, SecurityContext đã bị xoá nên phải lấy ở đây.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class RequestUserFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails u && u.getUserId() != null) {
            request.setAttribute(RequestStatsFilter.USER_ATTR, u.getUserId());
        }
        chain.doFilter(request, response);
    }
}
