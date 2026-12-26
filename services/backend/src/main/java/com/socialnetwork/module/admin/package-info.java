/**
 * Module admin: Trang quản trị (tổng quan, hiệu năng, nhật ký thao tác).
 *
 * <p>Số liệu tổng quan đọc thẳng các bảng của module khác bằng SQL chỉ-đọc (read model),
 * để không phải thêm API đếm vào từng module. Module khác chỉ được dùng package {@code api}.
 */
@ApplicationModule(displayName = "Quản trị")
package com.socialnetwork.module.admin;

import org.springframework.modulith.ApplicationModule;
