package com.socialnetwork.module.admin.internal.users;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;
import com.socialnetwork.module.admin.api.AuditLogApi;
import com.socialnetwork.module.file.api.FileQueryApi;
import com.socialnetwork.module.user.api.UserModerationApi;
import com.socialnetwork.module.user.api.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Quản lý người dùng: đọc bằng SQL chỉ-đọc (read model), ghi qua UserModerationApi của module user.
 * Mọi thao tác ghi đều vào nhật ký.
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    static final int MAX_BAN_DAYS = 3650;

    private final JdbcTemplate jdbc;
    private final UserModerationApi moderation;
    private final AuditLogApi audit;
    private final FileQueryApi fileQueryApi;

    private static final String SELECT = """
            SELECT u.id, u.username, p.full_name, u.email, u.phone, u.role, u.status, u.email_verified,
                   u.banned_until, u.ban_reason, u.created_at, p.avatar_file_id
            FROM identity.users u
            LEFT JOIN identity.user_profiles p ON p.user_id = u.id
            """;

    private RowMapper<AdminUserRow> rowMapper() {
        return (rs, i) -> {
            Timestamp until = rs.getTimestamp(9);
            UUID avatar = rs.getObject(12, UUID.class);
            return new AdminUserRow(
                    rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                    rs.getString(6), rs.getString(7), rs.getBoolean(8),
                    until == null ? null : until.toInstant(), rs.getString(10), rs.getTimestamp(11).toInstant(),
                    avatar == null ? null : fileQueryApi.urlOf(avatar));
        };
    }

    public Page<AdminUserRow> search(String q, String status, String role, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "\\_") + "%";
            where.append(" AND (LOWER(u.username) LIKE ? OR LOWER(COALESCE(p.full_name,'')) LIKE ?"
                    + " OR LOWER(COALESCE(u.email,'')) LIKE ? OR COALESCE(u.phone,'') LIKE ?)");
            args.add(like); args.add(like); args.add(like); args.add(like);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND u.status = ?");
            args.add(status.toUpperCase(Locale.ROOT));
        }
        if (role != null && !role.isBlank()) {
            where.append(" AND u.role = ?");
            args.add(role.toUpperCase(Locale.ROOT));
        }
        int p = Math.max(page, 0);
        int s = Math.min(Math.max(size, 1), 100);

        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM identity.users u LEFT JOIN identity.user_profiles p ON p.user_id = u.id"
                + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s);
        pageArgs.add(p * s);
        List<AdminUserRow> rows = jdbc.query(SELECT + where + " ORDER BY u.created_at DESC LIMIT ? OFFSET ?",
                rowMapper(), pageArgs.toArray());
        return new PageImpl<>(rows, PageRequest.of(p, s), total == null ? 0 : total);
    }

    public AdminUserDetail detail(UUID userId) {
        List<AdminUserRow> rows = jdbc.query(SELECT + " WHERE u.id = ?", rowMapper(), userId);
        if (rows.isEmpty()) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        List<Date> last = jdbc.query("SELECT MAX(day) FROM admin.user_activity WHERE user_id = ?",
                (rs, i) -> rs.getDate(1), userId);
        return new AdminUserDetail(rows.get(0),
                count("SELECT COUNT(*) FROM content.posts WHERE author_id = ? AND status = 'ACTIVE'", userId),
                count("SELECT COUNT(*) FROM content.comments WHERE user_id = ? AND status = 'ACTIVE'", userId),
                count("SELECT COUNT(*) FROM chat.messages WHERE sender_id = ?", userId),
                count("SELECT COUNT(*) FROM social_graph.friendships WHERE status = 'ACCEPTED' AND (requester_id = ? OR addressee_id = ?)", userId, userId),
                count("SELECT COUNT(*) FROM moderation.reports WHERE target_owner_id = ?", userId),
                count("SELECT COUNT(*) FROM moderation.reports WHERE target_owner_id = ? AND status = 'OPEN'", userId),
                last.isEmpty() || last.get(0) == null ? null : last.get(0).toLocalDate());
    }

    /** days = null: khoá vĩnh viễn */
    public void ban(UUID actorId, UUID userId, Integer days, String reason) {
        guard(actorId, userId);
        if (days != null && (days < 1 || days > MAX_BAN_DAYS)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Số ngày khoá từ 1 đến " + MAX_BAN_DAYS + ".");
        }
        Instant until = days == null ? null : Instant.now().plus(Duration.ofDays(days));
        moderation.ban(userId, until, reason);
        audit.record(actorId, "USER_BANNED", "USER", userId.toString(),
                (days == null ? "Khoá vĩnh viễn" : "Khoá " + days + " ngày")
                        + (reason == null || reason.isBlank() ? "" : ". Lý do: " + reason.strip()));
    }

    public void unban(UUID actorId, UUID userId) {
        moderation.unban(userId);
        audit.record(actorId, "USER_UNBANNED", "USER", userId.toString(), "Mở khoá tài khoản");
    }

    public void changeRole(UUID actorId, UUID userId, UserRole role) {
        if (actorId.equals(userId)) {
            throw new BusinessException(ErrorCode.ADMIN_ACTION_NOT_ALLOWED);
        }
        UserRole before = moderation.roleOf(userId);
        if (before == role) {
            return;
        }
        moderation.changeRole(userId, role);
        audit.record(actorId, "USER_ROLE_CHANGED", "USER", userId.toString(), "Đổi vai trò " + before + " → " + role);
    }

    /** Không tự khoá mình, không khoá admin khác (phải hạ quyền trước) */
    private void guard(UUID actorId, UUID userId) {
        if (actorId.equals(userId) || moderation.roleOf(userId) == UserRole.ADMIN) {
            throw new BusinessException(ErrorCode.ADMIN_ACTION_NOT_ALLOWED);
        }
    }

    private long count(String sql, Object... args) {
        Long v = jdbc.queryForObject(sql, Long.class, args);
        return v == null ? 0 : v;
    }

    static LocalDate today() {
        return LocalDate.now();
    }
}
