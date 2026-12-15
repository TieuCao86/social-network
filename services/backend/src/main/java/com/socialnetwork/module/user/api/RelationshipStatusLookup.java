package com.socialnetwork.module.user.api;

import java.util.Set;
import java.util.UUID;

/**
 * SPI (đảo phụ thuộc): module user CẦN biết quan hệ giữa hai user để hiển thị
 * khi tìm kiếm, nhưng không được phụ thuộc module relationship (relationship đã
 * phụ thuộc user, phụ thuộc ngược lại sẽ tạo vòng). Vì vậy user khai báo interface
 * này, module relationship cài đặt nó.
 */
public interface RelationshipStatusLookup {

    /**
     * Quan hệ nhìn từ phía currentUser, dạng tên trạng thái
     * (ví dụ NONE, FRIEND, PENDING_SENT...). Giá trị do module relationship quyết định.
     */
    String statusBetween(UUID currentUserId, UUID targetUserId);

    /** Id những người đang chặn hoặc bị userId chặn (loại khỏi kết quả tìm kiếm). */
    Set<UUID> blockedUserIds(UUID userId);
}
