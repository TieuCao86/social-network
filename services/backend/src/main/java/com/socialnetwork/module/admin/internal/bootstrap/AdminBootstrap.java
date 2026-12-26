package com.socialnetwork.module.admin.internal.bootstrap;

import com.socialnetwork.module.admin.api.AuditLogApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Lúc khởi động: tài khoản có email nằm trong ADMIN_EMAILS (cách nhau bởi dấu phẩy) được nâng lên ADMIN.
 * Đăng nhập lại sau khi deploy để token mang quyền mới.
 */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final AuditLogApi audit;
    private final List<String> emails;

    public AdminBootstrap(JdbcTemplate jdbc, AuditLogApi audit, @Value("${app.admin.emails:}") String emails) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.emails = parse(emails);
    }

    static List<String> parse(String raw) {
        if (raw == null) return List.of();
        return Arrays.stream(raw.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> s.contains("@"))
                .distinct()
                .toList();
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String email : emails) {
            try {
                List<String> ids = jdbc.queryForList(
                        "UPDATE identity.users SET role = 'ADMIN' WHERE LOWER(email) = ? AND role <> 'ADMIN' RETURNING id::text",
                        String.class, email);
                for (String id : ids) {
                    log.info("Đã nâng tài khoản {} lên ADMIN (ADMIN_EMAILS)", id);
                    audit.record(null, "ROLE_GRANTED_BY_CONFIG", "USER", id, "Nâng lên ADMIN qua biến ADMIN_EMAILS");
                }
            } catch (Exception ex) {
                log.warn("Không nâng được quyền admin từ ADMIN_EMAILS: {}", ex.getMessage());
            }
        }
    }
}
