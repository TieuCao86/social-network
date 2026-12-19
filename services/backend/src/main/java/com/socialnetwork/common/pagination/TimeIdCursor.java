// common/pagination/TimeIdCursor.java
package com.socialnetwork.common.pagination;

import com.socialnetwork.common.exception.BusinessException;
import com.socialnetwork.common.exception.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/** Cursor dạng base64url("createdAt|id"), sắp theo (created_at DESC, id DESC). */
public final class TimeIdCursor {

    public record Position(Instant createdAt, UUID id) {}

    /**
     * Vị trí "trước mọi bài" cho trang đầu.
     * Dùng giá trị biên thay vì null để chỉ cần 1 câu query
     * (PostgreSQL không đoán được kiểu của tham số null).
     */
    public static final Position START =
            new Position(Instant.parse("9999-12-31T23:59:59Z"), new UUID(-1L, -1L));

    private TimeIdCursor() {}

    public static String encode(Instant createdAt, UUID id) {
        String raw = createdAt.toString() + "|" + id;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static Position decode(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return START;
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int sep = raw.lastIndexOf('|');
            return new Position(Instant.parse(raw.substring(0, sep)), UUID.fromString(raw.substring(sep + 1)));
        } catch (RuntimeException e) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
    }
}