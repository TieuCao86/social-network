package com.socialnetwork.module.file.api;

import java.util.UUID;

/** Thông tin công khai của một file đã upload. */
public record FileInfo(
        UUID fileId,
        String contentType,
        long sizeBytes,
        UUID uploadedBy,
        String url
) {
}
