package com.socialnetwork.common.util;

import java.util.UUID;

public final class FileUrls {

    private static final String FILE_PATH = "/api/files/";

    private FileUrls() {
    }

    /**
     * Đường dẫn tải file theo id. Trả về null nếu fileId null
     * (ví dụ user chưa có ảnh đại diện).
     */
    public static String of(UUID fileId) {
        return fileId == null ? null : FILE_PATH + fileId;
    }
}