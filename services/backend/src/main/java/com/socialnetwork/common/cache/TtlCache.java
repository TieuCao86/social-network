package com.socialnetwork.common.cache;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Cache trong RAM, mỗi mục sống {@code ttl}, tối đa {@code maxSize} mục (đầy thì xoá sạch, đơn giản mà đủ dùng).
 * Chỉ đúng khi backend chạy 1 instance (như trên Render). Chạy nhiều instance thì phải đổi sang Redis.
 *
 * <p>{@link #evict} xoá ngay VÀ xoá thêm lần nữa sau khi transaction hiện tại commit:
 * nếu chỉ xoá ngay, một request đọc chen vào trước commit sẽ nạp lại dữ liệu cũ vào cache.
 */
public final class TtlCache<K, V> {

    private record Entry<V>(V value, long expiresAt) { }

    private final Map<K, Entry<V>> map = new ConcurrentHashMap<>();
    private final long ttlMillis;
    private final int maxSize;

    public TtlCache(Duration ttl, int maxSize) {
        this.ttlMillis = ttl.toMillis();
        this.maxSize = maxSize;
    }

    public V get(K key, Function<K, V> loader) {
        long now = System.currentTimeMillis();
        Entry<V> e = map.get(key);
        if (e != null && e.expiresAt() > now) {
            return e.value();
        }
        V value = loader.apply(key);
        put(key, value, now);
        return value;
    }

    /** Lấy nhiều khoá: khoá nào thiếu thì nạp một lượt bằng {@code loader} (truyền vào danh sách khoá thiếu). */
    public Map<K, V> getAll(Collection<K> keys, Function<List<K>, Map<K, V>> loader) {
        long now = System.currentTimeMillis();
        Map<K, V> result = new HashMap<>();
        List<K> missing = new java.util.ArrayList<>();
        for (K k : keys) {
            Entry<V> e = map.get(k);
            if (e != null && e.expiresAt() > now) {
                result.put(k, e.value());
            } else {
                missing.add(k);
            }
        }
        if (!missing.isEmpty()) {
            Map<K, V> loaded = loader.apply(missing);
            loaded.forEach((k, v) -> {
                result.put(k, v);
                put(k, v, now);
            });
        }
        return result;
    }

    @SafeVarargs
    public final void evict(K... keys) {
        for (K k : keys) {
            map.remove(k);
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    for (K k : keys) {
                        map.remove(k);
                    }
                }
            });
        }
    }

    public void clear() {
        map.clear();
    }

    public int size() {
        return map.size();
    }

    private void put(K key, V value, long now) {
        if (value == null || ttlMillis <= 0) {
            return;
        }
        if (map.size() >= maxSize) {
            map.clear();
        }
        map.put(key, new Entry<>(value, now + ttlMillis));
    }
}
