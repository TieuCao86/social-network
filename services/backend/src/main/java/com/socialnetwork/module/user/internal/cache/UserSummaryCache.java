package com.socialnetwork.module.user.internal.cache;

import com.socialnetwork.common.cache.TtlCache;
import com.socialnetwork.module.user.api.NotificationCategory;
import com.socialnetwork.module.user.api.UserPrivacy;
import com.socialnetwork.module.user.api.UserSummary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

/**
 * Cache tên, username, avatar của user (60 giây). Bảng tin, bình luận, thông báo đều cần
 * thông tin tác giả; đổi hồ sơ hoặc xoá tài khoản thì gọi {@link #evict}.
 *
 * <p>Thêm cache cài đặt riêng tư / thông báo: mỗi tin nhắn và mỗi thông báo đều phải đọc cài đặt
 * của người nhận. Đổi cài đặt thì gọi {@link #evictSettings}.
 */
@Component
public class UserSummaryCache {

    public final TtlCache<UUID, UserSummary> summaries;
    public final TtlCache<UUID, SettingsSnapshot> settings;

    /** Phần cài đặt mà module khác cần đọc thường xuyên */
    public record SettingsSnapshot(UserPrivacy privacy, Set<NotificationCategory> muted) { }

    /** app.cache.ttl-seconds=0 (trong test) thì coi như tắt cache */
    public UserSummaryCache(@Value("${app.cache.ttl-seconds:60}") long ttlSeconds) {
        summaries = new TtlCache<>(Duration.ofSeconds(ttlSeconds), 50_000);
        settings = new TtlCache<>(Duration.ofSeconds(ttlSeconds), 50_000);
    }

    public void evict(UUID userId) {
        summaries.evict(userId);
        settings.evict(userId);
    }

    public void evictSettings(UUID userId) {
        settings.evict(userId);
    }
}
