package com.socialnetwork.module.relationship.internal.cache;

import com.socialnetwork.common.cache.TtlCache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Cache danh sách bạn bè / đang theo dõi / bị chặn của từng người (60 giây).
 * Bảng tin gọi 3 danh sách này mỗi lần tải; mọi thay đổi quan hệ đều gọi {@link #evict} cho cả hai người.
 */
@Component
public class GraphCache {

    private static final int MAX = 20_000;

    public final TtlCache<UUID, List<UUID>> friends;
    public final TtlCache<UUID, List<UUID>> following;
    public final TtlCache<UUID, Set<UUID>> blocked;

    /** app.cache.ttl-seconds=0 (trong test) thì coi như tắt cache */
    public GraphCache(@Value("${app.cache.ttl-seconds:60}") long ttlSeconds) {
        Duration ttl = Duration.ofSeconds(ttlSeconds);
        friends = new TtlCache<>(ttl, MAX);
        following = new TtlCache<>(ttl, MAX);
        blocked = new TtlCache<>(ttl, MAX);
    }

    /** Quan hệ giữa các user này vừa đổi (kết bạn, huỷ, theo dõi, chặn...) */
    public void evict(UUID... userIds) {
        friends.evict(userIds);
        following.evict(userIds);
        blocked.evict(userIds);
    }

    /** Xoá tài khoản: nhiều người khác bị ảnh hưởng, xoá sạch cho đơn giản */
    public void clear() {
        friends.clear();
        following.clear();
        blocked.clear();
    }
}
