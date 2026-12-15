/**
 * Event công khai của module relationship.
 *
 * <p>Được publish bên trong transaction của thao tác ghi. Listener ở module khác
 * dùng {@code @ApplicationModuleListener} (Spring Modulith): chạy sau commit,
 * bất đồng bộ, transaction mới, và được lưu ở bảng event_publication để gửi lại
 * nếu xử lý lỗi.
 */
@NamedInterface("events")
package com.socialnetwork.module.relationship.api.event;

import org.springframework.modulith.NamedInterface;
