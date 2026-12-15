package com.socialnetwork.module.relationship.internal.cleanup;

import com.socialnetwork.module.user.api.event.UserDeleted;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Dọn dữ liệu module relationship khi user bị xoá (thay cho ON DELETE CASCADE).
 *
 * <p>@ApplicationModuleListener = chạy SAU KHI transaction xoá user commit,
 * bất đồng bộ, trong transaction mới. Event được lưu ở bảng event_publication:
 * nếu listener lỗi (ném exception), bản ghi vẫn ở trạng thái chưa hoàn tất và
 * được gửi lại khi app khởi động lại.
 */
@Component
@RequiredArgsConstructor
public class RelationshipUserDeletedListener {

    private final RelationshipUserDataCleaner cleaner;

    @ApplicationModuleListener
    public void onUserDeleted(UserDeleted event) {
        cleaner.purge(event.userId());
    }
}
