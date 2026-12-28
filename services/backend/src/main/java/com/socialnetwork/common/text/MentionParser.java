package com.socialnetwork.common.text;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tìm các @username trong văn bản. Username gồm chữ, số, dấu chấm, gạch dưới (2–50 ký tự).
 * Không bắt email (a@b.com) vì phía trước @ phải là đầu chuỗi hoặc khoảng trắng / dấu câu.
 */
public final class MentionParser {

    /** Tối đa số người được gắn thẻ trong 1 nội dung (chống spam thông báo) */
    public static final int MAX_MENTIONS = 20;

    private static final Pattern MENTION = Pattern.compile("(?<![\\p{L}\\p{N}_.@])@([A-Za-z0-9_.]{2,50})");

    private MentionParser() {}

    public static Set<String> extract(String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text == null || text.indexOf('@') < 0) {
            return out;
        }
        Matcher m = MENTION.matcher(text);
        while (m.find() && out.size() < MAX_MENTIONS) {
            String name = m.group(1);
            while (name.endsWith(".")) {
                name = name.substring(0, name.length() - 1); // "@an." cuối câu
            }
            if (name.length() >= 2) {
                out.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }
}
