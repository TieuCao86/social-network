package com.socialnetwork.module.post.internal.search;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Dựng tsquery từ chuỗi người dùng gõ.
 * Chỉ giữ chữ và số (mọi ngôn ngữ), nên kết quả không thể chứa cú pháp tsquery lạ
 * (&amp;, |, !, dấu nháy...). Mỗi từ khớp theo tiền tố: "chà" khớp "chào".
 */
public final class PostSearchQuery {

    static final int MAX_TERMS = 6;
    static final int MAX_TERM_LEN = 40;

    private PostSearchQuery() {}

    public static Optional<String> toTsQuery(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String q = Arrays.stream(raw.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(t -> !t.isBlank())
                .map(t -> t.length() > MAX_TERM_LEN ? t.substring(0, MAX_TERM_LEN) : t)
                .distinct()
                .limit(MAX_TERMS)
                .map(t -> t + ":*")
                .collect(Collectors.joining(" & "));
        return q.isEmpty() ? Optional.empty() : Optional.of(q);
    }
}
