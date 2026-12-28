package com.socialnetwork.module.user.internal.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.response.ApiResponse;
import com.socialnetwork.common.security.CustomUserDetails;
import com.socialnetwork.module.user.api.UserAccountStateApi;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Tài khoản đăng ký bằng email mà chưa xác minh: vẫn đăng nhập và xem được,
 * nhưng không được tạo nội dung (đăng bài, bình luận, nhắn tin, kết bạn, upload...).
 * Chặn tài khoản rác đăng ký bằng email không có thật.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 20)
public class EmailVerificationFilter extends OncePerRequestFilter {

    /** Các đường dẫn vẫn được gọi khi chưa xác minh */
    static final List<String> ALLOWED_PREFIXES = List.of(
            "/api/auth/",
            "/api/users/me",          // cài đặt, đổi mật khẩu, xoá tài khoản
            "/api/users/profile",     // sửa hồ sơ
            "/api/profiles/me",
            "/api/files",             // upload ảnh đại diện / ảnh bìa
            "/api/notifications/",
            "/api/chat/conversations/" // chỉ khớp .../read (xem điều kiện bên dưới)
    );

    private final UserAccountStateApi accountState;
    private final ObjectMapper objectMapper;
    /** Tắt trong test (app.email-verification.enforced=false) vì user test tạo sẵn chưa xác minh */
    private final boolean enforced;

    public EmailVerificationFilter(UserAccountStateApi accountState, ObjectMapper objectMapper,
                                   @Value("${app.email-verification.enforced:true}") boolean enforced) {
        this.accountState = accountState;
        this.objectMapper = objectMapper;
        this.enforced = enforced;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enforced) {
            return true;
        }
        String m = request.getMethod();
        if ("GET".equals(m) || "HEAD".equals(m) || "OPTIONS".equals(m)) {
            return true;
        }
        return isAllowed(request.getRequestURI());
    }

    static boolean isAllowed(String uri) {
        if (!uri.startsWith("/api/")) {
            return true;
        }
        if (uri.startsWith("/api/chat/conversations/")) {
            return uri.endsWith("/read"); // đánh dấu đã xem thì được, gửi tin thì không
        }
        return ALLOWED_PREFIXES.stream().anyMatch(uri::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails u
                && accountState.isEmailVerificationPending(u.getUserId())) {
            ErrorCode code = ErrorCode.EMAIL_NOT_VERIFIED;
            response.setStatus(code.getHttpStatus().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(), ApiResponse.<Void>error(code));
            return;
        }
        chain.doFilter(request, response);
    }
}
