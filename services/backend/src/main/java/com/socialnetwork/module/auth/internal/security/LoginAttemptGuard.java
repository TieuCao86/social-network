package com.socialnetwork.module.auth.internal.security;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.common.ratelimit.RateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

/**
 * Khoá đăng nhập theo TÀI KHOẢN: sai 5 lần trong 15 phút thì khoá 15 phút,
 * kể cả khi kẻ tấn công đổi IP liên tục. Đăng nhập đúng thì xoá bộ đếm.
 */
@Component
public class LoginAttemptGuard {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_WINDOW = Duration.ofMinutes(15);

    private final RateLimiter rateLimiter;
    private final boolean enabled;

    public LoginAttemptGuard(RateLimiter rateLimiter,
                             @Value("${app.rate-limit.enabled:true}") boolean enabled) {
        this.rateLimiter = rateLimiter;
        this.enabled = enabled;
    }

    public void checkNotLocked(String login) {
        if (enabled && rateLimiter.blockedFor(key(login), MAX_FAILURES) > 0) {
            throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS);
        }
    }

    public void recordFailure(String login) {
        if (enabled) {
            rateLimiter.hit(key(login), MAX_FAILURES, LOCK_WINDOW);
        }
    }

    public void reset(String login) {
        rateLimiter.reset(key(login));
    }

    private static String key(String login) {
        return "login-fail:" + (login == null ? "" : login.trim().toLowerCase(Locale.ROOT));
    }
}