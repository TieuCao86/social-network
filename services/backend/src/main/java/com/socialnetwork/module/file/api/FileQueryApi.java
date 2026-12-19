package com.socialnetwork.module.file.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy vấn chỉ đọc về file cho các module khác (kiểm tra file đính kèm, lấy URL).
 */
public interface FileQueryApi {

    Optional<FileInfo> findById(UUID fileId);

    /** Lấy theo lô (1 query). Id không tồn tại sẽ không có trong map. */
    Map<UUID, FileInfo> findAllByIds(Collection<UUID> fileIds);

    /** File tồn tại và do chính userId upload. */
    boolean isOwnedBy(UUID fileId, UUID userId);

    /** Đường dẫn tải file, null nếu fileId null. Không truy vấn DB. */
    String urlOf(UUID fileId);

    Map<UUID, FileInfo> assertOwnedBy(Collection<UUID> fileIds, UUID userId);
}
